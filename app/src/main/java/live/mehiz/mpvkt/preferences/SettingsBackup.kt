package live.mehiz.mpvkt.preferences

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.FileNotFoundException

/**
 * Export and import of the app's whole preference file as XML.
 *
 * The format is a flat list of key/type/value entries, so it carries every
 * setting the app has, the video filter presets included, without knowing what
 * any of them mean. Import replaces the current settings: the file is parsed
 * completely first and only then written, in one editor transaction, so a
 * malformed file changes nothing.
 */
object SettingsBackup {
  private const val TAG_ROOT = "mpvktSettings"
  private const val TAG_PREFERENCES = "preferences"
  private const val TAG_PREFERENCE = "preference"
  private const val ATTR_KEY = "key"
  private const val ATTR_TYPE = "type"

  private const val TYPE_STRING = "string"
  private const val TYPE_INT = "int"
  private const val TYPE_LONG = "long"
  private const val TYPE_FLOAT = "float"
  private const val TYPE_BOOLEAN = "boolean"
  private const val TYPE_STRING_SET = "stringSet"
  private const val STRING_SET_SEPARATOR = "|||"

  const val DEFAULT_FILENAME = "mpvkt-settings.xml"

  suspend fun export(context: Context, outputUri: Uri): Int? = withContext(Dispatchers.IO) {
    runCatching {
      val prefs = PreferenceManager.getDefaultSharedPreferences(context)
      var written = 0
      context.contentResolver.openOutputStream(outputUri)?.use { outputStream ->
        val serializer = Xml.newSerializer()
        serializer.setOutput(outputStream, "UTF-8")
        serializer.startDocument("UTF-8", true)
        serializer.startTag(null, TAG_ROOT)
        serializer.startTag(null, TAG_PREFERENCES)
        prefs.all.forEach { (key, value) ->
          val type = when (value) {
            is Boolean -> TYPE_BOOLEAN
            is Int -> TYPE_INT
            is Long -> TYPE_LONG
            is Float -> TYPE_FLOAT
            is String -> TYPE_STRING
            is Set<*> -> TYPE_STRING_SET
            else -> null
          } ?: return@forEach
          val text = when (value) {
            is Set<*> -> value.joinToString(STRING_SET_SEPARATOR) { it.toString() }
            else -> value.toString()
          }
          serializer.startTag(null, TAG_PREFERENCE)
          serializer.attribute(null, ATTR_KEY, key)
          serializer.attribute(null, ATTR_TYPE, type)
          serializer.text(text)
          serializer.endTag(null, TAG_PREFERENCE)
          written++
        }
        serializer.endTag(null, TAG_PREFERENCES)
        serializer.endTag(null, TAG_ROOT)
        serializer.endDocument()
      } ?: throw FileNotFoundException(outputUri.toString())
      written
    }.getOrNull()
  }

  suspend fun import(context: Context, inputUri: Uri): Int? = withContext(Dispatchers.IO) {
    runCatching {
      val parsed = mutableMapOf<String, Any>()
      context.contentResolver.openInputStream(inputUri)?.use { inputStream ->
        val parser = Xml.newPullParser()
        parser.setInput(inputStream, "UTF-8")
        var event = parser.eventType
        var key: String? = null
        var type: String? = null
        var text: String? = null
        while (event != XmlPullParser.END_DOCUMENT) {
          when (event) {
            XmlPullParser.START_TAG -> if (parser.name == TAG_PREFERENCE) {
              key = parser.getAttributeValue(null, ATTR_KEY)
              type = parser.getAttributeValue(null, ATTR_TYPE)
              text = null
            }
            XmlPullParser.TEXT -> text = parser.text
            XmlPullParser.END_TAG -> if (parser.name == TAG_PREFERENCE) {
              val k = key
              val t = type
              val raw = text ?: ""
              if (k != null && t != null) {
                when (t) {
                  TYPE_BOOLEAN -> raw.toBooleanStrictOrNull()?.let { parsed[k] = it }
                  TYPE_INT -> raw.toIntOrNull()?.let { parsed[k] = it }
                  TYPE_LONG -> raw.toLongOrNull()?.let { parsed[k] = it }
                  TYPE_FLOAT -> raw.toFloatOrNull()?.let { parsed[k] = it }
                  TYPE_STRING -> parsed[k] = raw
                  TYPE_STRING_SET -> parsed[k] = if (raw.isEmpty()) {
                    emptySet<String>()
                  } else {
                    raw.split(STRING_SET_SEPARATOR).toSet()
                  }
                }
              }
              key = null
              type = null
              text = null
            }
          }
          event = parser.next()
        }
      } ?: throw FileNotFoundException(inputUri.toString())
      if (parsed.isEmpty()) throw IllegalArgumentException("no settings in file")
      val editor = PreferenceManager.getDefaultSharedPreferences(context).edit()
      editor.clear()
      parsed.forEach { (k, v) ->
        when (v) {
          is Boolean -> editor.putBoolean(k, v)
          is Int -> editor.putInt(k, v)
          is Long -> editor.putLong(k, v)
          is Float -> editor.putFloat(k, v)
          is String -> editor.putString(k, v)
          is Set<*> -> editor.putStringSet(k, v.map { it.toString() }.toSet())
        }
      }
      editor.commit()
      parsed.size
    }.getOrNull()
  }
}
