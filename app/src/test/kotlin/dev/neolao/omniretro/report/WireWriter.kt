package dev.neolao.omniretro.report

import java.io.ByteArrayOutputStream

/** A tiny protobuf writer for the tests: the fields of a message, in the order they are added. */
class WireWriter {
    private val out = ByteArrayOutputStream()

    fun varint(
        field: Int,
        value: Long,
    ): WireWriter {
        rawVarint((field shl 3).toLong())
        rawVarint(value)
        return this
    }

    fun text(
        field: Int,
        value: String,
    ) = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun bytes(
        field: Int,
        value: ByteArray,
    ): WireWriter {
        rawVarint(((field shl 3) or 2).toLong())
        rawVarint(value.size.toLong())
        out.write(value)
        return this
    }

    fun message(
        field: Int,
        value: WireWriter,
    ) = bytes(field, value.build())

    /** A fixed 64-bit field, which the reader must skip. */
    fun fixed64(
        field: Int,
        value: Long,
    ): WireWriter {
        rawVarint(((field shl 3) or 1).toLong())
        for (shift in 0 until 64 step 8) {
            out.write(((value ushr shift) and 0xff).toInt())
        }
        return this
    }

    fun build(): ByteArray = out.toByteArray()

    private fun rawVarint(value: Long) {
        var rest = value
        while (rest and 0x7f.inv().toLong() != 0L) {
            out.write(((rest and 0x7f) or 0x80).toInt())
            rest = rest ushr 7
        }
        out.write(rest.toInt())
    }
}
