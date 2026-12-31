package dev.neolao.omniretro.companion

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

const val ZELDA_CRC = 0x777AAC2FL

/** A manifest with two changes, one with the mark `cheat` that older companions carry, and values that no change names. */
const val MANIFEST = """{
  "api": 1,
  "name": "Test",
  "games": [{ "console": "supernintendo", "crc": "777aac2f" }],
  "values": {
    "item": { "at": "0x7E0202", "type": "u8" },
    "money": { "at": "0x7EF360", "type": "u16" },
    "module": { "at": "0x7E0010", "type": "u8" }
  },
  "changes": {
    "choose": { "values": ["item"] },
    "rich": { "values": ["money"], "cheat": true }
  }
}"""

fun zipOf(vararg files: Pair<String, ByteArray>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        for ((name, bytes) in files) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

fun companionZip(manifest: String = MANIFEST): ByteArray =
    zipOf("index.html" to "<p>".toByteArray(), "companion.json" to manifest.toByteArray())
