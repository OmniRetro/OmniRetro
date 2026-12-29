package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import java.io.IOException

private val SDMC_ID = "0".repeat(32)
internal val SDMC_PATH = listOf("Azahar", "sdmc", "Nintendo 3DS", SDMC_ID, SDMC_ID)
private const val TITLE_SAVE_FOLDER = "data"
private val HEX_ID = Regex("[0-9A-Fa-f]{8}")

private enum class SaveKind(
    val folderName: String,
) {
    TITLE("title"),
    EXTDATA("extdata"),
}

private val SAVE_NAME =
    Regex("(${SaveKind.entries.joinToString("|") { it.folderName }})-([0-9A-Fa-f]{8})-([0-9A-Fa-f]{8})")

private class SaveId(
    val kind: SaveKind,
    val high: String,
    val low: String,
)

private fun parseSaveName(name: String): SaveId? {
    val found = SAVE_NAME.matchEntire(name)
    if (found == null) {
        return null
    }
    val (kind, high, low) = found.destructured
    return SaveId(SaveKind.entries.single { it.folderName == kind }, high, low)
}

/** The folder of the save [id] in [root]; null when absent and not [create]. */
private fun locate(
    root: Folder,
    id: SaveId,
    create: Boolean,
): Folder? {
    var parts = listOf(id.kind.folderName, id.high, id.low)
    if (id.kind == SaveKind.TITLE) {
        parts = parts + TITLE_SAVE_FOLDER
    }
    return descend(root, parts, create)
}

/**
 * A 3DS save is the save data of a title, or one extra data, in the tree Azahar keeps under `Azahar/sdmc/Nintendo 3DS`, the
 * layout Azahar uses with RetroArch too. Its name is `title-<high>-<low>` or `extdata-<high>-<low>`, the ids of the
 * title in hexadecimal as found in the folders, and its files are those of `title/<high>/<low>/data` (the folder `00000001`
 * and its `.metadata` file) or of `extdata/<high>/<low>`, with their sub-folders. The installed titles, updates and DLC of
 * `title/<high>/<low>/content` are no save.
 */
internal object ThreeDsSaveData : SaveDataLayout {
    override val system = THREE_DS_SYSTEM
    override val recordName = "3ds-saves.txt"

    // shortcut: the core writes its files itself and nothing tells a half-written save, so none is held back; upgrade if one is found.
    override val settleMillis = 0L

    override fun inSaveFolder(systemFolder: Folder): Folder = sdmcFolder(systemFolder)

    override fun inCoreSaves(coreSaves: Folder): Folder = sdmcFolder(coreSaves)

    private fun sdmcFolder(parent: Folder): Folder {
        val folder = descend(parent, SDMC_PATH, create = true)
        if (folder == null) {
            throw IOException("Cannot create the 3DS save folder")
        }
        return folder
    }

    override fun stored(root: Folder): Map<String, StoredSave> {
        val saves = mutableMapOf<String, StoredSave>()
        for (kind in SaveKind.entries) {
            for ((ids, idFolder) in idFoldersOf(root, kind)) {
                val saveFolder = savesFolderOf(kind, idFolder)
                val save = saveFolder?.let { storedTree(it) }
                if (save != null && !save.isEmpty) {
                    saves["${kind.folderName}-$ids"] = save
                }
            }
        }
        return saves
    }

    /** The folders `<kind>/<high>/<low>` of [root] by `<high>-<low>`. */
    private fun idFoldersOf(
        root: Folder,
        kind: SaveKind,
    ): Map<String, Folder> {
        val highs =
            root
                .folders()[kind.folderName]
                ?.folders()
                .orEmpty()
                .filterKeys { HEX_ID.matches(it) }
        return highs
            .flatMap { (high, highFolder) ->
                highFolder.folders().filterKeys { HEX_ID.matches(it) }.map { (low, folder) -> "$high-$low" to folder }
            }.toMap()
    }

    private fun savesFolderOf(
        kind: SaveKind,
        idFolder: Folder,
    ): Folder? {
        if (kind == SaveKind.TITLE) {
            return idFolder.subfolder(TITLE_SAVE_FOLDER, create = false)
        }
        return idFolder
    }

    override fun read(
        root: Folder,
        name: String,
    ): SaveFiles? {
        val id = parseSaveName(name)
        if (id == null) {
            return null
        }
        val folder = locate(root, id, create = false)
        if (folder == null) {
            return null
        }
        return storedTree(folder).files.ifEmpty { null }
    }

    override fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    ) {
        val id = parseSaveName(name)
        if (id == null) {
            throw IOException("Not a 3DS save name: $name")
        }
        val wanted = save.orEmpty()
        if (!wanted.keys.all { isSafeSavePath(it) }) {
            throw IOException("A file of the 3DS save $name is outside it")
        }
        val folder = locate(root, id, create = wanted.isNotEmpty())
        if (folder == null) {
            return
        }
        writeTree(folder, name, wanted)
    }

    override fun isWhole(save: SaveFiles): Boolean = true
}
