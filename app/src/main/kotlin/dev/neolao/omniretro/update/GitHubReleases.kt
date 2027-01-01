package dev.neolao.omniretro.update

import dev.neolao.omniretro.PROJECT_REPOSITORY
import dev.neolao.omniretro.untrusted.readCapped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MS = 15_000
private const val BUFFER_BYTES = 64 * 1024

/** What asking GitHub for the latest release gave. */
sealed interface Fetch<out T : Any> {
    /** GitHub answered: [release] is null when there is no installable final release. */
    data class Fetched<T : Any>(
        val release: T?,
    ) : Fetch<T>

    data object Unreachable : Fetch<Nothing>
}

/** Null when [address] cannot even be opened. */
private fun open(address: String): HttpURLConnection? {
    val connection: HttpURLConnection
    try {
        connection = URL(address).openConnection() as HttpURLConnection
    } catch (_: IOException) {
        return null
    }
    connection.connectTimeout = TIMEOUT_MS
    connection.readTimeout = TIMEOUT_MS
    connection.setRequestProperty("User-Agent", "OmniRetro")
    return connection
}

/** Maps the HTTP [status] of the latest-release call to its result, read by [parse]; [readBody] is only called on a 200. */
fun <T : Any> fetchResult(
    status: Int,
    parse: (String) -> T?,
    readBody: () -> String,
): Fetch<T> {
    if (status == HttpURLConnection.HTTP_NOT_FOUND) {
        return Fetch.Fetched(null)
    }
    if (status != HttpURLConnection.HTTP_OK) {
        return Fetch.Unreachable
    }
    try {
        return Fetch.Fetched(parse(readBody()))
    } catch (_: IOException) {
        return Fetch.Unreachable
    }
}

/** Asks GitHub for the latest final release of OmniRetro. */
suspend fun fetchLatest(): Fetch<Release> = fetchLatestOf(PROJECT_REPOSITORY) { parseLatestRelease(it, deviceAbi()) }

/** Asks GitHub for the latest trial of OmniRetro, among its newest releases. */
suspend fun fetchLatestTrial(): Fetch<Release> =
    fetchFrom("https://api.github.com/repos/$PROJECT_REPOSITORY/releases") { parseLatestTrial(it, deviceAbi()) }

/**
 * Asks GitHub for the latest release of [repository], `owner/name`, read by [parse]; any network failure or refusal is
 * [Fetch.Unreachable].
 */
suspend fun <T : Any> fetchLatestOf(
    repository: String,
    parse: (String) -> T?,
): Fetch<T> = fetchFrom("https://api.github.com/repos/$repository/releases/latest", parse)

private suspend fun <T : Any> fetchFrom(
    address: String,
    parse: (String) -> T?,
): Fetch<T> =
    withContext(Dispatchers.IO) {
        val connection = open(address)
        if (connection == null) {
            return@withContext Fetch.Unreachable
        }
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            fetchResult(connection.responseCode, parse) { readCapped(connection.inputStream).toString(Charsets.UTF_8) }
        } catch (_: IOException) {
            Fetch.Unreachable
        } finally {
            connection.disconnect()
        }
    }

/**
 * Downloads the [size] bytes of [url] to [target], reporting the bytes received; false when it fails or is incomplete.
 * Nothing is left behind on failure or cancellation.
 */
suspend fun download(
    url: String,
    size: Long,
    target: File,
    onProgress: (Long) -> Unit,
): Boolean =
    withContext(Dispatchers.IO) {
        target.delete()
        val connection = open(url)
        if (connection == null) {
            return@withContext false
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext false
            }
            saveStream(connection.inputStream, size, target, onProgress)
        } catch (_: IOException) {
            false
        } finally {
            connection.disconnect()
        }
    }

/**
 * Copies [input] to [target] through a temporary file of its own, renamed once exactly [size] bytes came;
 * false otherwise. An older [target] is removed first; the temporary file never outlives the call.
 */
suspend fun saveStream(
    input: InputStream,
    size: Long,
    target: File,
    onProgress: (Long) -> Unit,
): Boolean {
    target.delete()
    val folder = target.absoluteFile.parentFile
    folder.mkdirs()
    val part = File.createTempFile("OmniRetro-update", ".part", folder)
    try {
        val received = copy(input, size, part, onProgress)
        return received == size && part.renameTo(target)
    } catch (_: IOException) {
        return false
    } finally {
        part.delete()
    }
}

/** The bytes written to [part]; it stops at the first block past [size], so an endless [input] cannot fill the device. */
private suspend fun copy(
    input: InputStream,
    size: Long,
    part: File,
    onProgress: (Long) -> Unit,
): Long {
    var received = 0L
    val buffer = ByteArray(BUFFER_BYTES)
    input.use {
        part.outputStream().use { output ->
            while (received <= size) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) {
                    break
                }
                output.write(buffer, 0, count)
                received += count
                onProgress(received)
            }
        }
    }
    return received
}
