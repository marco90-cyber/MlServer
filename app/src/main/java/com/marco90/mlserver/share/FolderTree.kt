package com.marco90.mlserver.share

import java.io.File

/** Solo le cartelle scelte di [base]: in cima compaiono quelle, il resto non esiste. */
class FolderTree(private val base: ShareTree, folders: List<String>) : ShareTree {
    /** Nome mostrato -> percorso vero. La memoria intera non si può scegliere. */
    private val chosen: Map<String, String> = LinkedHashMap<String, String>().also { out ->
        for (path in folders.map { it.trim('/') }.filter { it.isNotEmpty() }.distinct()) {
            val name = path.substringAfterLast('/')
            var shown = name
            var n = 2
            while (shown in out) shown = "$name (${n++})"
            out[shown] = path
        }
    }

    override fun resolve(vpath: String): File? {
        val parts = vpath.split('/').filter { it.isNotEmpty() }
        if (parts.any { it == "." || it == ".." }) return null
        if (parts.isEmpty()) return base.resolve("/")
        val folder = chosen[parts.first()] ?: return null
        return base.resolve("/" + (listOf(folder) + parts.drop(1)).joinToString("/"))
    }

    override fun list(dir: File): List<Pair<String, File>> =
        if (dir.canonicalPath != base.resolve("/")?.canonicalPath) base.list(dir)
        else chosen.mapNotNull { (name, path) -> base.resolve("/$path")?.takeIf { it.isDirectory }?.let { name to it } }

    override fun isRoot(f: File): Boolean = base.isRoot(f)
}
