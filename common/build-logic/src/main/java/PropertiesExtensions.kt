//
// © 2026-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
//

import java.io.File
import java.util.Properties

private val unescapedComma = Regex("""(?<!\\),""")

/** Loads [file], which must exist. */
internal fun loadProperties(file: File): Properties {
    check(file.exists()) { "Properties file not found: ${file.absolutePath}" }
    return Properties().also { props -> file.inputStream().use { props.load(it) } }
}

/** Returns the trimmed value of [key]. Fails if the key is missing from [fileName] or its value is blank. */
internal fun Properties.require(
    key: String,
    fileName: String,
): String =
    getProperty(key)?.trim()?.ifEmpty { null }
        ?: error("Required key '$key' is missing or empty in $fileName.")

/** Splits a comma-separated property value into a trimmed list without blank entries. */
internal fun Properties.splitList(key: String): List<String> =
    splitCommaSeparated(getProperty(key).orEmpty()).filter { it.isNotBlank() }

/**
 * Splits [value] at its commas and trims the entries. A comma after a backslash belongs to the entry.
 *
 * `.properties` files need a second backslash, because a single one is dropped when they are loaded:
 * `flags=-ObjC,-Wl\\,-weak_framework\\,Foo` has the entries `-ObjC` and `-Wl,-weak_framework,Foo`.
 */
fun splitCommaSeparated(value: String): List<String> = value.split(unescapedComma).map { it.replace("\\,", ",").trim() }
