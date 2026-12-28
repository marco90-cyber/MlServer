package com.marco90.mlserver.share

import java.io.File

/** Le cartelle che i server mostrano: percorsi virtuali che partono da "/". */
interface ShareTree {
    fun resolve(vpath: String): File?
    /** Contenuto di una cartella come (nome mostrato, file). */
    fun list(dir: File): List<Pair<String, File>>
    /** La radice di una memoria: non si elimina né si rinomina. */
    fun isRoot(f: File): Boolean
}
