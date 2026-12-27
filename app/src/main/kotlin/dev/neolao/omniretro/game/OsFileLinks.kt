package dev.neolao.omniretro.game

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import dev.neolao.omniretro.save.FileLinks
import java.io.File
import java.io.IOException

/** The links of the phone's file system. */
internal object OsFileLinks : FileLinks {
    override fun isLink(file: File): Boolean {
        try {
            return OsConstants.S_ISLNK(Os.lstat(file.path).st_mode)
        } catch (e: ErrnoException) {
            return false
        }
    }

    override fun link(
        target: File,
        link: File,
    ) {
        try {
            Os.symlink(target.path, link.path)
        } catch (e: ErrnoException) {
            throw IOException("Cannot link ${link.path} to ${target.path}", e)
        }
    }
}
