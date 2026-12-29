package dev.neolao.omniretro.report

import java.io.IOException
import java.io.InputStream

/** The most of a trace of Android that is read: a larger one is read up to there and flagged as incomplete. */
const val TRACE_LIMIT_BYTES = 32 * 1024 * 1024

// Fields of `tombstone.proto` (Android) that are read; every other one is skipped, so no memory dump, map, open file,
// command line, user id nor security label is ever decoded.
private const val TOMBSTONE_ARCH = 1
private const val TOMBSTONE_TID = 6
private const val TOMBSTONE_SIGNAL = 10
private const val TOMBSTONE_ABORT_MESSAGE = 14
private const val TOMBSTONE_CAUSES = 15
private const val TOMBSTONE_THREADS = 16
private const val TOMBSTONE_LOG_BUFFERS = 18
private const val TOMBSTONE_CRASH_DETAILS = 21
private const val INITIAL_BUFFER_BYTES = 64 * 1024
private const val WIRE_VARINT = 0
private const val WIRE_FIXED64 = 1
private const val WIRE_LENGTH = 2
private const val WIRE_FIXED32 = 5

/** The architecture of the crashed process, in the order of `tombstone.proto`; [addressDigits] is how many hexadecimal digits an address has. */
enum class Architecture(
    val addressDigits: Int,
) {
    ARM32(8),
    ARM64(16),
    X86(8),
    X86_64(16),
    RISCV64(16),
    NONE(16),
}

data class TombstoneFrame(
    val relativePc: Long,
    val functionName: String,
    val functionOffset: Long,
    val fileName: String,
    val buildId: String,
)

data class TombstoneThread(
    val id: Int,
    val name: String,
    val notes: List<String>,
    val frames: List<TombstoneFrame>,
    val registers: List<Pair<String, Long>>,
)

data class TombstoneLog(
    val priority: Int,
    val pid: Int,
    val tag: String,
    val message: String,
)

/** What a tombstone says; a fact it does not hold is null or empty. [complete] is false when the stream was cut or malformed. */
data class Tombstone(
    val architecture: Architecture? = null,
    val signalNumber: Int? = null,
    val signalName: String? = null,
    val signalCode: Int? = null,
    val signalCodeName: String? = null,
    val faultAddress: Long? = null,
    val abortMessage: String? = null,
    val causes: List<String> = emptyList(),
    val crashDetails: List<Pair<String, String>> = emptyList(),
    val crashedThread: TombstoneThread? = null,
    val otherThreads: List<TombstoneThread> = emptyList(),
    val logs: List<TombstoneLog> = emptyList(),
    val complete: Boolean = true,
)

/** One field met in a message: [from] until [to] is the content of a length-delimited field. */
private class WireField(
    val number: Int,
    val value: Long,
    val from: Int,
    val to: Int,
)

/** The bytes read from a stream, [intact] when all of it was read within [TRACE_LIMIT_BYTES]. */
class LimitedBytes(
    val data: ByteArray,
    val size: Int,
    val intact: Boolean,
)

/** Reads [input] up to [TRACE_LIMIT_BYTES]; a stream that fails gives what was read before it. */
fun readLimited(input: InputStream): LimitedBytes {
    var data = ByteArray(INITIAL_BUFFER_BYTES)
    var size = 0
    var intact = true
    try {
        while (true) {
            if (size == data.size) {
                if (data.size >= TRACE_LIMIT_BYTES) {
                    intact = input.read() < 0
                    break
                }
                data = data.copyOf((data.size * 2).coerceAtMost(TRACE_LIMIT_BYTES))
            }
            val count = input.read(data, size, data.size - size)
            if (count < 0) {
                break
            }
            size += count
        }
    } catch (_: IOException) {
        intact = false
    }
    return LimitedBytes(data, size, intact)
}

/**
 * The tombstone in [input], read as far as it goes: a stream that fails, is cut, is malformed or passes
 * [TRACE_LIMIT_BYTES] gives what was read before, with [Tombstone.complete] false.
 */
fun readTombstone(input: InputStream): Tombstone {
    val bytes = readLimited(input)
    return parseTombstone(bytes.data, bytes.size, bytes.intact)
}

private fun parseTombstone(
    data: ByteArray,
    size: Int,
    intact: Boolean,
): Tombstone {
    var tombstone = Tombstone()
    val causes = mutableListOf<String>()
    val details = mutableListOf<Pair<String, String>>()
    val threads = mutableListOf<TombstoneThread>()
    val logs = mutableListOf<TombstoneLog>()
    var crashedId: Long? = null
    val parsed =
        forEachField(data, 0, size) { field ->
            when (field.number) {
                TOMBSTONE_ARCH ->
                    tombstone =
                        tombstone.copy(architecture = Architecture.entries.getOrNull(field.value.toInt()))
                TOMBSTONE_TID -> crashedId = field.value
                TOMBSTONE_SIGNAL -> tombstone = withSignal(tombstone, data, field)
                TOMBSTONE_ABORT_MESSAGE -> tombstone = tombstone.copy(abortMessage = textOf(data, field))
                TOMBSTONE_CAUSES -> causes += causeOf(data, field)
                TOMBSTONE_THREADS -> threadOf(data, field)?.let { threads += it }
                TOMBSTONE_LOG_BUFFERS -> logs += logsOf(data, field)
                TOMBSTONE_CRASH_DETAILS -> details += detailOf(data, field)
            }
        }
    val crashed = threads.firstOrNull { it.id.toLong() == crashedId }
    return tombstone.copy(
        causes = causes,
        crashDetails = details,
        crashedThread = crashed,
        otherThreads = threads.filter { it !== crashed },
        logs = logs,
        complete = parsed && intact,
    )
}

private fun withSignal(
    tombstone: Tombstone,
    data: ByteArray,
    field: WireField,
): Tombstone {
    var result = tombstone
    var hasFaultAddress = false
    var faultAddress = 0L
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            1 -> result = result.copy(signalNumber = inner.value.toInt())
            2 -> result = result.copy(signalName = textOf(data, inner))
            3 -> result = result.copy(signalCode = inner.value.toInt())
            4 -> result = result.copy(signalCodeName = textOf(data, inner))
            8 -> hasFaultAddress = inner.value != 0L
            9 -> faultAddress = inner.value
        }
    }
    if (hasFaultAddress || faultAddress != 0L) {
        result = result.copy(faultAddress = faultAddress)
    }
    return result
}

private fun causeOf(
    data: ByteArray,
    field: WireField,
): List<String> {
    val causes = mutableListOf<String>()
    forEachField(data, field.from, field.to) { inner ->
        if (inner.number == 1) {
            causes += textOf(data, inner)
        }
    }
    return causes
}

private fun detailOf(
    data: ByteArray,
    field: WireField,
): List<Pair<String, String>> {
    var name = ""
    var value = ""
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            1 -> name = textOf(data, inner)
            2 -> value = textOf(data, inner)
        }
    }
    return listOf(name to value)
}

/** A `map<uint32, Thread>` entry: the thread is its second field. */
private fun threadOf(
    data: ByteArray,
    field: WireField,
): TombstoneThread? {
    var thread: TombstoneThread? = null
    forEachField(data, field.from, field.to) { entry ->
        if (entry.number == 2) {
            thread = readThread(data, entry)
        }
    }
    return thread
}

private fun readThread(
    data: ByteArray,
    field: WireField,
): TombstoneThread {
    var id = 0
    var name = ""
    val notes = mutableListOf<String>()
    val frames = mutableListOf<TombstoneFrame>()
    val registers = mutableListOf<Pair<String, Long>>()
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            1 -> id = inner.value.toInt()
            2 -> name = textOf(data, inner)
            3 -> registers += registerOf(data, inner)
            4 -> frames += frameOf(data, inner)
            7 -> notes += textOf(data, inner)
        }
    }
    return TombstoneThread(id, name, notes, frames, registers)
}

private fun registerOf(
    data: ByteArray,
    field: WireField,
): Pair<String, Long> {
    var name = ""
    var value = 0L
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            1 -> name = textOf(data, inner)
            2 -> value = inner.value
        }
    }
    return name to value
}

private fun frameOf(
    data: ByteArray,
    field: WireField,
): TombstoneFrame {
    var relativePc = 0L
    var function = ""
    var offset = 0L
    var file = ""
    var buildId = ""
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            1 -> relativePc = inner.value
            4 -> function = textOf(data, inner)
            5 -> offset = inner.value
            6 -> file = textOf(data, inner)
            8 -> buildId = textOf(data, inner)
        }
    }
    return TombstoneFrame(relativePc, function, offset, file, buildId)
}

private fun logsOf(
    data: ByteArray,
    field: WireField,
): List<TombstoneLog> {
    val logs = mutableListOf<TombstoneLog>()
    forEachField(data, field.from, field.to) { buffer ->
        if (buffer.number == 2) {
            logs += logOf(data, buffer)
        }
    }
    return logs
}

private fun logOf(
    data: ByteArray,
    field: WireField,
): TombstoneLog {
    var priority = 0
    var pid = 0
    var tag = ""
    var message = ""
    forEachField(data, field.from, field.to) { inner ->
        when (inner.number) {
            2 -> pid = inner.value.toInt()
            4 -> priority = inner.value.toInt()
            5 -> tag = textOf(data, inner)
            6 -> message = textOf(data, inner)
        }
    }
    return TombstoneLog(priority, pid, tag, message)
}

private fun textOf(
    data: ByteArray,
    field: WireField,
): String = String(data, field.from, field.to - field.from, Charsets.UTF_8)

/**
 * Calls [onField] for each field of the message held in [data] from [start] until [end]. A length that passes [end] is
 * cut to it. Returns false when the message was cut or malformed: the fields before that were delivered.
 */
private fun forEachField(
    data: ByteArray,
    start: Int,
    end: Int,
    onField: (WireField) -> Unit,
): Boolean {
    var position = start
    while (position < end) {
        val tag = varintAt(data, position, end) ?: return false
        val number = (tag.first ushr 3).toInt()
        if (number == 0) {
            return false
        }
        position = deliverField(data, number, (tag.first and 7).toInt(), tag.second, end, onField) ?: return false
    }
    return true
}

/** Delivers the field of [number] whose content starts at [position]; the position after it, null when it is cut or unknown. */
private fun deliverField(
    data: ByteArray,
    number: Int,
    wireType: Int,
    position: Int,
    end: Int,
    onField: (WireField) -> Unit,
): Int? {
    when (wireType) {
        WIRE_VARINT -> {
            val read = varintAt(data, position, end) ?: return null
            onField(WireField(number, read.first, position, position))
            return read.second
        }
        WIRE_FIXED64 -> return fixedField(number, position, 8, end, onField)
        WIRE_FIXED32 -> return fixedField(number, position, 4, end, onField)
        WIRE_LENGTH -> return lengthField(data, number, position, end, onField)
        else -> return null
    }
}

private fun fixedField(
    number: Int,
    position: Int,
    size: Int,
    end: Int,
    onField: (WireField) -> Unit,
): Int? {
    if (size > end - position) {
        return null
    }
    onField(WireField(number, 0, position, position))
    return position + size
}

/** A length-delimited field; a length that passes [end], even near [Long.MAX_VALUE], is cut to it and the message is cut. */
private fun lengthField(
    data: ByteArray,
    number: Int,
    position: Int,
    end: Int,
    onField: (WireField) -> Unit,
): Int? {
    val length = varintAt(data, position, end) ?: return null
    val from = length.second
    val fits = length.first in 0..(end - from).toLong()
    var to = end
    if (fits) {
        to = from + length.first.toInt()
    }
    onField(WireField(number, 0, from, to))
    if (!fits) {
        return null
    }
    return to
}

/** The varint at [position] and the position after it; null when it is cut by [end] or too long. */
private fun varintAt(
    data: ByteArray,
    position: Int,
    end: Int,
): Pair<Long, Int>? {
    var result = 0L
    var shift = 0
    var next = position
    while (next < end && shift < 64) {
        val byte = data[next].toInt()
        next += 1
        result = result or ((byte and 0x7f).toLong() shl shift)
        if (byte and 0x80 == 0) {
            return result to next
        }
        shift += 7
    }
    return null
}
