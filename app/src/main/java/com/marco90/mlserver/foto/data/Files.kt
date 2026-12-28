package com.marco90.mlserver.foto.data

import android.os.Environment
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.util.Locale

val ROOT: File get() = Environment.getExternalStorageDirectory()

fun extOf(name: String) = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

// Usati solo se Android non conosce l'estensione
private val IMAGE = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "dng")
private val VIDEO = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts", "flv", "wmv")
private val AUDIO = setOf("mp3", "flac", "wav", "ogg", "opus", "m4a", "aac", "wma", "alac", "aiff", "dsf", "ape", "mka")
private val TEXT = setOf(
    "txt", "md", "log", "json", "xml", "html", "htm", "css", "js", "kt", "kts", "java", "py", "c", "cpp", "h",
    "sh", "ini", "cfg", "conf", "yml", "yaml", "csv", "srt", "properties", "gradle", "sql", "toml", "nfo", "lrc"
)

fun mimeOf(name: String): String {
    val ext = extOf(name)
    if (ext == "apk") return "application/vnd.android.package-archive"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
        in TEXT -> "text/plain"
        in IMAGE -> "image/*"
        in VIDEO -> "video/*"
        in AUDIO -> "audio/*"
        else -> "*/*"
    }
}

// ---------- Formattazione ----------

fun formatSize(bytes: Long, binary: Boolean = false): String {
    val unit = if (binary) 1024.0 else 1000.0
    if (bytes < unit) return "$bytes B"
    val units = if (binary) listOf("KiB", "MiB", "GiB", "TiB") else listOf("kB", "MB", "GB", "TB")
    var v = bytes / unit
    var i = 0
    while (v >= unit && i < units.lastIndex) { v /= unit; i++ }
    return if (v >= 100) String.format(Locale.ITALIAN, "%.0f %s", v, units[i])
    else String.format(Locale.ITALIAN, "%.1f %s", v, units[i])
}

/**
 * "foto.jpg", 2 -> "foto (2).jpg"; file nascosti: ".dati.json" -> ".dati (2).json",
 * mentre ".bashrc" (solo il punto iniziale) resta intero -> ".bashrc (2)".
 */
fun numberedName(name: String, i: Int): String {
    val dot = name.lastIndexOf('.')
    val hasExt = dot > 0 && dot < name.length - 1
    val base = if (hasExt) name.substring(0, dot) else name
    val ext = if (hasExt) name.substring(dot) else ""
    return "$base ($i)$ext"
}

/** Primo nome non ancora usato: "foto.jpg" -> "foto (1).jpg" -> "foto (2).jpg"... */
inline fun freeName(name: String, taken: (String) -> Boolean): String {
    if (!taken(name)) return name
    var i = 1
    while (taken(numberedName(name, i))) i++
    return numberedName(name, i)
}

/** Nome libero nella cartella: "foto.jpg" -> "foto (1).jpg". */
fun uniqueFile(dir: File, name: String): File = File(dir, freeName(name) { File(dir, it).exists() })

/** Dimensione del buffer usata per copiare i file. */
const val COPY_BUFFER = 256 * 1024

/**
 * Da percorso "virtuale" (FTP / browser) a file reale dentro [root], senza poter uscire dalla radice
 * (né con "..", né con collegamenti simbolici). [rootCanon] = root.canonicalPath.
 */
fun resolveInside(root: File, rootCanon: String, vpath: String): File? {
    val parts = ArrayList<String>()
    vpath.split('/').forEach { seg ->
        when (seg) {
            "", "." -> {}
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
            else -> parts += seg
        }
    }
    val f = File(root, parts.joinToString("/"))
    return try {
        val c = f.canonicalPath
        if (c == rootCanon || c.startsWith("$rootCanon/")) f else null
    } catch (_: IOException) { null }
}

/** Percorso "virtuale" di [f] rispetto a [root] ("/" per la radice). */
fun virtualPath(root: File, f: File): String = f.absolutePath.removePrefix(root.absolutePath).ifEmpty { "/" }

fun invalidName(name: String): String? = when {
    name.isBlank() -> "Il nome non può essere vuoto"
    name.any { it in "\\/:*?\"<>|" } -> "Il nome non può contenere \\ / : * ? \" < > |"
    else -> null
}
