package com.marco90.mlserver.share

import com.marco90.mlserver.foto.net.ShareFs
import java.io.File

/** Memoria principale più schede SD e unità USB, come negli altri server. */
class PhoneTree(root: File, private val showHidden: Boolean) : ShareTree {
    private val fs = ShareFs(root)
    override fun resolve(vpath: String): File? = fs.resolve(vpath)
    override fun list(dir: File): List<Pair<String, File>> = fs.list(dir, showHidden)
    override fun isRoot(f: File): Boolean = fs.isRoot(f)
}
