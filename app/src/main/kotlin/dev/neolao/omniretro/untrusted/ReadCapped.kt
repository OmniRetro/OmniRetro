package dev.neolao.omniretro.untrusted

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException

private const val MAX_BYTES = 5 * 1024 * 1024
private const val BUFFER_BYTES = 16 * 1024
private const val DEADLINE_SECONDS = 60L
private const val NANOS_PER_SECOND = 1_000_000_000L

/**
 * All of [input], closed at the end; an [IOException] past [maxBytes] (5 MiB unless told), a [SocketTimeoutException]
 * past [deadlineSeconds] of reading (a minute unless told).
 */
internal fun readCapped(
    input: InputStream,
    maxBytes: Int = MAX_BYTES,
    deadlineSeconds: Long = DEADLINE_SECONDS,
): ByteArray {
    val deadline = System.nanoTime() + deadlineSeconds * NANOS_PER_SECOND
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    input.use {
        while (true) {
            val count = it.read(buffer)
            if (count < 0) {
                return output.toByteArray()
            }
            output.write(buffer, 0, count)
            if (output.size() > maxBytes) {
                throw IOException("The answer is too large")
            }
            if (System.nanoTime() > deadline) {
                throw SocketTimeoutException("The answer is too slow")
            }
        }
    }
}
