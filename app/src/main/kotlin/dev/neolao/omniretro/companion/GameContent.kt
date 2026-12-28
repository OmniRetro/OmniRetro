package dev.neolao.omniretro.companion

import dev.neolao.omniretro.rom.copierHeaderSize
import java.io.File
import java.io.RandomAccessFile

/**
 * At most [size] bytes of the game of [system] in [file] from [start], counted after a copier header like its CRC: fewer at
 * its end, none after it. Blocking. @throws java.io.IOException
 */
fun gameContentOf(
    file: File,
    system: String,
    start: Long,
    size: Int,
): ByteArray =
    RandomAccessFile(file, "r").use {
        val from = start + copierHeaderSize(system, it.length())
        val left = (it.length() - from).coerceIn(0, size.toLong())
        val bytes = ByteArray(left.toInt())
        it.seek(from)
        it.readFully(bytes)
        bytes
    }
