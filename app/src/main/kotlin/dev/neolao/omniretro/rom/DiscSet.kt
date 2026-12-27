package dev.neolao.omniretro.rom

/**
 * The files that make one disc game (ADR 036). [discs] are the file names to start from, in disc order: a `.cue`, `.gdi`, `.chd`, `.pbp` or GameCube
 * image each; [hidden] are the other files of the set, which the library does not list: the later discs, the tracks of a sheet and the `.m3u`.
 * [name] is what the game is called when no database names it.
 */
class DiscSet(
    val name: String,
    val discs: List<String>,
    val hidden: Set<String>,
)

internal const val CUE = "cue"

/** The tracks of a Dreamcast disc. */
internal const val GDI = "gdi"
internal const val M3U = "m3u"
private const val BYTE_ORDER_MARK = "\uFEFF"
private val DISC_NUMBER = Regex("""^(.*?) ?\(Disc (\d+)\)(.*)\.([^.]+)$""", RegexOption.IGNORE_CASE)
private val DISC_MARK = Regex("""\s*\(disc\s?\d+( of \d+)?\)""", RegexOption.IGNORE_CASE)

/** Track number, first sector, type, sector size, then the file name, between quotes or not, and an offset. */
private val GDI_TRACK_LINE = Regex("""^\d+\s+\d+\s+\d+\s+\d+\s+(?:"([^"]+)"|(\S+))\s+\d+$""")
private val CUE_FILE_LINE = Regex("""^FILE\s+(.+)$""", RegexOption.IGNORE_CASE)

/** [title] without its first "(Disc N)" or "(Disc N of M)" mark wherever it sits; the tags after it stay. */
fun withoutDiscMark(title: String): String = title.replaceFirst(DISC_MARK, "")

/** True when [title] holds a mark [withoutDiscMark] removes. */
fun hasDiscMark(title: String): Boolean = DISC_MARK.containsMatchIn(title)

/** True for a text file that lists the files of a disc game, whose content the library reads. */
fun isDiscSheet(fileName: String): Boolean = fileName.substringAfterLast('.', "").lowercase() in setOf(CUE, GDI, M3U)

/** True for a sheet that lists the tracks of one disc, false for an `.m3u`, which lists discs. */
internal fun isTrackSheet(fileName: String): Boolean = extensionOf(fileName) in setOf(CUE, GDI)

/** The file names the sheet [fileName] with content [text] lists: its tracks for a `.cue` or a `.gdi`, its disc lines for an `.m3u`. */
fun sheetReferences(
    fileName: String,
    text: String,
): List<String> {
    if (extensionOf(fileName) == M3U) {
        return m3uDiscNames(text)
    }
    if (extensionOf(fileName) == GDI) {
        return gdiTrackNames(text)
    }
    return cueFileNames(text)
}

/** The file names of the track lines of the `.gdi` [text], in order; its first line, a count, and any other line are ignored. */
fun gdiTrackNames(text: String): List<String> =
    text
        .removePrefix(BYTE_ORDER_MARK)
        .lines()
        .mapNotNull { GDI_TRACK_LINE.find(it.trim()) }
        .map { it.groupValues[1].ifEmpty { it.groupValues[2] } }

/** The file names of the FILE lines of the `.cue` [text], in order; any other line is ignored. */
fun cueFileNames(text: String): List<String> {
    val names = ArrayList<String>()
    for (line in text.removePrefix(BYTE_ORDER_MARK).lines()) {
        val rest = CUE_FILE_LINE.find(line.trim())?.groupValues?.get(1)
        if (rest != null) {
            names += cueFileName(rest.trim())
        }
    }
    return names
}

/** The name in the rest of a FILE line: between quotes, else everything before the file type word. */
private fun cueFileName(rest: String): String {
    if (rest.startsWith('"')) {
        return rest.drop(1).substringBefore('"')
    }
    if (rest.contains(' ')) {
        return rest.substringBeforeLast(' ').trim()
    }
    return rest
}

/** The disc file names of the `.m3u` [text], in order; blank lines and `#` comments are skipped. */
fun m3uDiscNames(text: String): List<String> =
    text
        .removePrefix(BYTE_ORDER_MARK)
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith('#') }

/** The file names of [names] by lowercase name: a sheet's spelling often differs in case from the file (SAF, Windows dumps). */
fun namesByLowercase(names: List<String>): Map<String, String> {
    val byLowercase = LinkedHashMap<String, String>()
    for (name in names) {
        byLowercase.putIfAbsent(name.lowercase(), name)
    }
    return byLowercase
}

/**
 * The disc sets among the file [names] of one folder; [references] holds the file names each sheet lists,
 * matched to [names] whatever their case.
 * An `.m3u` decides its set from the files it cites that are in [names]; the other files named "(Disc N)" are grouped
 * when two or more differ only by N and [groupsDiscs] accepts them, unless the `.m3u` took one of them;
 * every other `.cue` or `.gdi` is a set of its own.
 */
fun discSetsOf(
    names: List<String>,
    references: Map<String, List<String>>,
    groupsDiscs: (String) -> Boolean,
): List<DiscSet> {
    val present = namesByLowercase(names)
    val sets = ArrayList<DiscSet>()
    val claimed = HashSet<String>()
    for (m3u in names.filter { extensionOf(it) == M3U }) {
        val discs =
            references[m3u]
                .orEmpty()
                .mapNotNull { present[it.lowercase()] }
                .filter { it !in claimed }
                .distinct()
        if (discs.isNotEmpty()) {
            sets += discSet(baseNameOf(m3u), discs, references, present, extra = setOf(m3u))
            claimed += discs
        }
    }
    for ((name, discs) in numberedDiscs(names.filter(groupsDiscs))) {
        if (discs.none { it in claimed }) {
            sets += discSet(name, discs, references, present)
            claimed += discs
        }
    }
    for (sheet in names.filter { isTrackSheet(it) && it !in claimed }) {
        sets += discSet(baseNameOf(sheet), listOf(sheet), references, present)
    }
    return sets
}

private fun discSet(
    name: String,
    discs: List<String>,
    references: Map<String, List<String>>,
    present: Map<String, String>,
    extra: Set<String> = emptySet(),
): DiscSet {
    val tracks =
        discs
            .filter { isTrackSheet(it) }
            .flatMap { references[it].orEmpty() }
            .mapNotNull { present[it.lowercase()] }
    return DiscSet(name, discs, discs.drop(1).toSet() + tracks + extra)
}

/** The groups of two or more files named alike but for "(Disc N)", each with its name without it, in disc order. */
private fun numberedDiscs(names: List<String>): List<Pair<String, List<String>>> {
    val groups = LinkedHashMap<Triple<String, String, String>, MutableList<Pair<Int, String>>>()
    for (name in names) {
        val match = DISC_NUMBER.matchEntire(name)
        val extension = extensionOf(name)
        val number = match?.groupValues?.get(2)?.toIntOrNull()
        if (match != null && number != null && extension != M3U) {
            val key = Triple(match.groupValues[1].trimEnd(), match.groupValues[3], extension)
            groups.getOrPut(key) { ArrayList() } += number to name
        }
    }
    return groups
        .filterValues { it.size >= 2 }
        .map { (key, discs) -> (key.first + key.second) to discs.sortedBy { it.first }.map { it.second } }
}

internal fun baseNameOf(fileName: String): String = fileName.substringBeforeLast('.')
