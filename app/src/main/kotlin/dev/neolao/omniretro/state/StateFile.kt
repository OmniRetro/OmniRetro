package dev.neolao.omniretro.state

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * One save state: the emulator [state] with its [png] screenshot (empty when none), taken at [takenAt]
 * (epoch milliseconds) by core [coreId]. [srmAtStart] and [srmAtWrite] are the SHA-256 of the save RAM
 * when the session started and when this state was written; null when there was no save RAM.
 * [disc] is the index of the disc in the drive when the core had several, else null.
 */
class StateFile(
    val coreId: String,
    val takenAt: Long,
    val srmAtStart: ByteArray?,
    val srmAtWrite: ByteArray?,
    val png: ByteArray,
    val state: ByteArray,
    val disc: Int? = null,
)

/** What a list of states shows of a [StateFile]: everything but the emulator state, which can weigh tens of megabytes. */
class StateSummary(
    val coreId: String,
    val takenAt: Long,
    val png: ByteArray,
)

sealed interface StateSummaryDecode {
    data class Valid(
        val summary: StateSummary,
    ) : StateSummaryDecode

    data class Invalid(
        val reason: String,
    ) : StateSummaryDecode
}

sealed interface StateDecode {
    data class Valid(
        val file: StateFile,
    ) : StateDecode

    data class Invalid(
        val reason: String,
    ) : StateDecode
}

private const val MAGIC = "OMNISTATE"
private const val VERSION = 2

/** Version 2 with the state deflated. */
private const val VERSION_COMPRESSED = 3

/** No state is larger: a bigger size in a file is refused before anything is allocated. */
private const val MAX_STATE_SIZE = 512 * 1024 * 1024

/** The most a deflate stream can expand: a size claiming more cannot be true. */
private const val MAX_DEFLATE_RATIO = 1032

/**
 * A state goes through zlib in pieces of this size: since Android 16 at the latest, each call copies the whole array it is
 * given, so a state of 155 MB given at once took over 30 seconds to read (ADR 058).
 */
private const val ZLIB_PIECE_SIZE = 64 * 1024

/** The version before the disc field, still read. */
private const val VERSION_WITHOUT_DISC = 1
private const val HASH_SIZE = 32

/** SHA-256 of save RAM bytes, as stored in a [StateFile]. */
fun saveRamHash(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

/**
 * Layout, big-endian: magic, u16 version, u16 core id length + UTF-8 core id, i64 takenAt, then for
 * each hash a u8 length (0 or 32) and the hash, u32 png length + png, u32 state length + state, u16 disc
 * (0 for none, else the disc index plus one; absent from version 1), and the SHA-256 of everything before it.
 * With [compress] the version is 3 and the state is a deflate stream: u32 state length, u32 stream length, the stream.
 */
fun encodeStateFile(
    file: StateFile,
    compress: Boolean,
): ByteArray {
    val core = file.coreId.toByteArray(Charsets.UTF_8)
    val stored = storedState(file.state, compress)
    var version = VERSION
    var storedLengthSize = 0
    if (compress) {
        version = VERSION_COMPRESSED
        storedLengthSize = Int.SIZE_BYTES
    }
    val bodySize =
        MAGIC.length + Short.SIZE_BYTES + Short.SIZE_BYTES + core.size + Long.SIZE_BYTES +
            hashFieldSize(file.srmAtStart) + hashFieldSize(file.srmAtWrite) +
            Int.SIZE_BYTES + file.png.size + Int.SIZE_BYTES + storedLengthSize + stored.size + Short.SIZE_BYTES
    val bytes = ByteArray(bodySize + HASH_SIZE)
    val out = ByteBuffer.wrap(bytes)
    out.put(MAGIC.toByteArray(Charsets.US_ASCII))
    out.putShort(version.toShort())
    out.putShort(core.size.toShort())
    out.put(core)
    out.putLong(file.takenAt)
    putHash(out, file.srmAtStart)
    putHash(out, file.srmAtWrite)
    out.putInt(file.png.size)
    out.put(file.png)
    out.putInt(file.state.size)
    if (compress) {
        out.putInt(stored.size)
    }
    out.put(stored)
    out.putShort(discField(file.disc).toShort())
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(bytes, 0, bodySize)
    digest.digest(bytes, bodySize, HASH_SIZE)
    return bytes
}

/** The state as the file holds it: raw, or deflated when [compress]. */
private fun storedState(
    state: ByteArray,
    compress: Boolean,
): ByteArray {
    if (!compress) {
        return state
    }
    val out = ByteArrayOutputStream()
    val deflater = Deflater(Deflater.BEST_SPEED)
    try {
        DeflaterOutputStream(out, deflater, ZLIB_PIECE_SIZE).use { output ->
            for (start in state.indices step ZLIB_PIECE_SIZE) {
                output.write(state, start, minOf(ZLIB_PIECE_SIZE, state.size - start))
            }
        }
    } finally {
        deflater.end()
    }
    return out.toByteArray()
}

/** [stored] inflated to exactly [size] bytes; null when [size] is not believable or the stream is not exactly that long. */
private fun inflated(
    stored: ByteArray,
    size: Int,
): ByteArray? {
    if (size < 0 || size > MAX_STATE_SIZE || size / MAX_DEFLATE_RATIO > stored.size) {
        return null
    }
    // The size is a claim of the file: the array is only allocated once the stream has proved it.
    if (inflatedLength(stored, size + 1L) != size.toLong()) {
        return null
    }
    val state = arrayOrNull(size)
    if (state == null) {
        return null
    }
    var filled = 0
    inflate(stored, limit = size.toLong()) { piece, count ->
        piece.copyInto(state, filled, 0, count)
        filled += count
    }
    return state
}

/** Null when the memory of the app cannot hold it: a state from elsewhere can really hold what it claims. */
private fun arrayOrNull(size: Int): ByteArray? {
    try {
        return ByteArray(size)
    } catch (_: OutOfMemoryError) {
        return null
    }
}

/** How many bytes [stored] inflates to, counted no further than [limit]; -1 when it is not a whole deflate stream. */
private fun inflatedLength(
    stored: ByteArray,
    limit: Long,
): Long {
    var length = 0L
    val whole = inflate(stored, limit) { _, count -> length += count }
    if (!whole) {
        return -1
    }
    return length
}

/** Gives [onPiece] what [stored] inflates to, piece by piece, until [limit] is reached; false when it is not a whole deflate stream. */
private fun inflate(
    stored: ByteArray,
    limit: Long,
    onPiece: (ByteArray, Int) -> Unit,
): Boolean {
    val piece = ByteArray(ZLIB_PIECE_SIZE)
    val inflater = Inflater()
    var length = 0L
    try {
        InflaterInputStream(ByteArrayInputStream(stored), inflater, ZLIB_PIECE_SIZE).use { input ->
            while (length < limit) {
                val count = input.read(piece)
                if (count < 0) {
                    return true
                }
                onPiece(piece, count)
                length += count
            }
        }
    } catch (e: IOException) {
        return false
    } finally {
        inflater.end()
    }
    return true
}

private fun discField(disc: Int?): Int {
    if (disc == null) {
        return 0
    }
    return disc + 1
}

private fun discOfField(field: Int): Int? {
    if (field <= 0) {
        return null
    }
    return field - 1
}

private fun hashFieldSize(hash: ByteArray?): Int {
    if (hash == null) {
        return Byte.SIZE_BYTES
    }
    return Byte.SIZE_BYTES + HASH_SIZE
}

private fun putHash(
    out: ByteBuffer,
    hash: ByteArray?,
) {
    if (hash == null) {
        out.put(0)
        return
    }
    out.put(HASH_SIZE.toByte())
    out.put(hash)
}

/** The state in [bytes], or [StateDecode.Invalid] for anything that is not a whole, known container. */
fun decodeStateFile(bytes: ByteArray): StateDecode {
    val parsed = parse(bytes, keepState = true)
    if (parsed is Parsed.Bad) {
        return StateDecode.Invalid(parsed.reason)
    }
    return StateDecode.Valid((parsed as Parsed.Good).file)
}

/** Checks [bytes] like [decodeStateFile] but copies out only what a list shows, never the state. */
fun decodeStateSummary(bytes: ByteArray): StateSummaryDecode {
    val parsed = parse(bytes, keepState = false)
    if (parsed is Parsed.Bad) {
        return StateSummaryDecode.Invalid(parsed.reason)
    }
    val file = (parsed as Parsed.Good).file
    return StateSummaryDecode.Valid(StateSummary(file.coreId, file.takenAt, file.png))
}

private sealed interface Parsed {
    /** [file] holds an empty state when the parse skipped it. */
    class Good(
        val file: StateFile,
    ) : Parsed

    class Bad(
        val reason: String,
    ) : Parsed
}

private fun parse(
    bytes: ByteArray,
    keepState: Boolean,
): Parsed {
    if (bytes.size < MAGIC.length + HASH_SIZE) {
        return Parsed.Bad("too short")
    }
    val bodySize = bytes.size - HASH_SIZE
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(bytes, 0, bodySize)
    val footerMatches = MessageDigest.isEqual(digest.digest(), bytes.copyOfRange(bodySize, bytes.size))
    if (!footerMatches) {
        return Parsed.Bad("checksum mismatch")
    }
    val cursor = Cursor(ByteBuffer.wrap(bytes, 0, bodySize))
    if (!cursor.take(MAGIC.length).contentEquals(MAGIC.toByteArray(Charsets.US_ASCII))) {
        return Parsed.Bad("not a state file")
    }
    val version = cursor.unsigned(Short.SIZE_BYTES)
    if (version != VERSION && version != VERSION_WITHOUT_DISC && version != VERSION_COMPRESSED) {
        return Parsed.Bad("unknown version")
    }
    val coreId = cursor.take(cursor.unsigned(Short.SIZE_BYTES)).toString(Charsets.UTF_8)
    val takenAt = cursor.long()
    val srmAtStart = cursor.hash()
    val srmAtWrite = cursor.hash()
    val png = cursor.take(cursor.unsigned(Int.SIZE_BYTES))
    val stateSize = cursor.unsigned(Int.SIZE_BYTES)
    val state = readState(cursor, version, stateSize, keepState)
    if (state == null) {
        return Parsed.Bad("corrupt state")
    }
    var disc: Int? = null
    if (version != VERSION_WITHOUT_DISC) {
        disc = discOfField(cursor.unsigned(Short.SIZE_BYTES))
    }
    if (!cursor.endedExactly()) {
        return Parsed.Bad("bad lengths")
    }
    return Parsed.Good(StateFile(coreId, takenAt, srmAtStart, srmAtWrite, png, state, disc))
}

/** The state of [size] bytes the cursor is at, as [version] stores it; empty when not [keepState]; null when its stream is corrupt. */
private fun readState(
    cursor: Cursor,
    version: Int,
    size: Int,
    keepState: Boolean,
): ByteArray? {
    if (version != VERSION_COMPRESSED) {
        return cursor.take(size, keep = keepState)
    }
    val stored = cursor.take(cursor.unsigned(Int.SIZE_BYTES), keep = keepState)
    if (!keepState) {
        return ByteArray(0)
    }
    return inflated(stored, size)
}

/**
 * Reads [body] front to back. Every length is checked against what remains before anything is
 * allocated; a read past the end or a bad hash length marks the cursor failed and returns an empty value.
 */
private class Cursor(
    private val body: ByteBuffer,
) {
    private var failed = false

    /** The next [length] bytes; with [keep] false they are stepped over and an empty array comes back. */
    fun take(
        length: Int,
        keep: Boolean = true,
    ): ByteArray {
        if (length < 0 || length > body.remaining()) {
            failed = true
            return ByteArray(0)
        }
        if (!keep) {
            body.position(body.position() + length)
            return ByteArray(0)
        }
        val bytes = ByteArray(length)
        body.get(bytes)
        return bytes
    }

    /** A big-endian integer of [size] bytes (1, 2 or 4), unsigned below 4; negative when cut or when 4 bytes exceed an Int. */
    fun unsigned(size: Int): Int {
        if (size > body.remaining()) {
            failed = true
            return -1
        }
        if (size == Byte.SIZE_BYTES) {
            return body.get().toInt() and 0xFF
        }
        if (size == Short.SIZE_BYTES) {
            return body.getShort().toInt() and 0xFFFF
        }
        return body.getInt()
    }

    fun long(): Long {
        if (Long.SIZE_BYTES > body.remaining()) {
            failed = true
            return 0
        }
        return body.getLong()
    }

    fun hash(): ByteArray? {
        val length = unsigned(Byte.SIZE_BYTES)
        if (length == 0) {
            return null
        }
        if (length != HASH_SIZE) {
            failed = true
            return null
        }
        return take(HASH_SIZE)
    }

    fun endedExactly(): Boolean = !failed && !body.hasRemaining()
}
