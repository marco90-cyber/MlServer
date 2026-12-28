package com.marco90.mlserver.foto.data

import com.marco90.mlserver.foto.net.Net
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Stato dello spostamento del backup sulla scheda SD. */
data class MoveState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val message: String? = null)

/**
 * Sposta la cartella "Backup" dalla memoria principale alla scheda SD, un file alla volta:
 * copia, controlla la dimensione, mantiene la data e solo dopo elimina l'originale.
 * Se si interrompe, rilanciandolo riprende da dove era rimasto.
 */
object SdMove {
    val state = MutableStateFlow(MoveState())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val source: File get() = File(ROOT, "Backup")

    fun sdCard(): Volume? = Volumes.extras().firstOrNull { !it.usb }

    fun start() {
        if (state.value.running) return
        val sd = sdCard() ?: return
        state.value = MoveState(running = true)
        scope.launch {
            val message = try {
                move(source, File(sd.dir, "Backup"))
            } catch (e: Exception) {
                "Spostamento interrotto: ${e.message}. I file non ancora spostati sono rimasti dov'erano."
            }
            AppLog.i("File", message)
            state.value = MoveState(message = message)
        }
    }

    private fun move(from: File, to: File): String {
        val files = from.walkTopDown().filter { it.isFile }.toList()
        val bytes = files.sumOf { it.length() }
        val free = to.parentFile?.usableSpace ?: 0L
        if (bytes > free) return "Spazio insufficiente sulla scheda SD: servono ${bytes / 1_000_000} MB, liberi ${free / 1_000_000} MB."
        var undated = 0
        files.forEachIndexed { i, f ->
            state.value = MoveState(running = true, done = i, total = files.size)
            var target = File(to, f.relativeTo(from).path)
            target.parentFile?.mkdirs()
            // Stesso nome ma contenuto diverso: si tengono entrambi
            var n = 1
            while (target.exists() && !sameContent(f, target)) {
                target = File(target.parentFile, "${f.nameWithoutExtension} (${n++})" + if (f.extension.isEmpty()) "" else ".${f.extension}")
            }
            if (!target.exists()) {
                val part = File(target.path + ".part")
                try {
                    f.copyTo(part, overwrite = true)
                    if (part.length() != f.length() || !part.renameTo(target)) throw java.io.IOException("copia non riuscita di ${f.name}")
                } finally {
                    part.delete()
                }
            }
            if (!target.setLastModified(f.lastModified())) undated++
            if (!f.delete()) throw java.io.IOException("impossibile eliminare ${f.name}")
            Net.scan(f)
            Net.scan(target)
        }
        // Toglie le cartelle rimaste vuote
        from.walkBottomUp().filter { it.isDirectory }.forEach { it.delete() }
        return "Spostati ${files.size} file sulla scheda SD." +
            if (undated > 0) " Per $undated file la scheda non ha accettato la data originale." else ""
    }

    private fun sameContent(a: File, b: File): Boolean {
        if (a.length() != b.length()) return false
        a.inputStream().buffered().use { x ->
            b.inputStream().buffered().use { y ->
                while (true) {
                    val c = x.read()
                    if (c != y.read()) return false
                    if (c < 0) return true
                }
            }
        }
    }
}
