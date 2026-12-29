package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.rom.DREAMCAST_SYSTEM
import dev.neolao.omniretro.rom.GAMECUBE_SYSTEM
import dev.neolao.omniretro.rom.PS2_SYSTEM
import dev.neolao.omniretro.rom.PSP_SYSTEM
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import java.io.IOException
import java.nio.ByteBuffer

/**
 * How an emulator that keeps its in-game saves itself, in files, lays them out. The rules of [syncSaveData] and
 * [SaveDataSession] are the same for each; a save is a name and its [SaveFiles]. A name comes from outside (a folder, a
 * backup): every layout refuses one it does not build itself.
 */
internal sealed interface SaveDataLayout {
    val system: String

    /** The file of the app's core-saves folder that records what was copied between the app and the save folder. */
    val recordName: String

    /** How long after a game saved its files are certainly all written, 0 when the emulator writes at once. */
    val settleMillis: Long

    /** Where the save folder of [systemFolder] keeps the saves; created. Throws [java.io.IOException]. */
    fun inSaveFolder(systemFolder: Folder): Folder

    /** Where the emulator keeps its saves in [coreSaves], the folder it is given; created. Throws [java.io.IOException]. */
    fun inCoreSaves(coreSaves: Folder): Folder

    /** Every save of [root] by name, as [inSaveFolder] or [inCoreSaves] gave it. */
    fun stored(root: Folder): Map<String, StoredSave>

    /** The save [name] of [root]; null when absent. */
    fun read(
        root: Folder,
        name: String,
    ): SaveFiles?

    /** Makes the save [name] of [root] hold exactly [save] (null: nothing). Throws [java.io.IOException]. */
    fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    )

    /** The name [game] is recorded, backed up and set aside under: its own, unless its save is the one of every game. */
    fun ownerOf(game: String): String = game

    /** The saves known to be those of the game without a record of it having written them. */
    val ownSaves: Set<String> get() = emptySet()

    /** False for a save the emulator may be writing, or was killed writing: it is neither copied nor taken for a change. */
    fun isWhole(save: SaveFiles): Boolean
}

/** The consoles whose games play with one memory card file, chosen by [MemoryCardChoice]. */
val MEMORY_CARD_SYSTEMS: Set<String> = setOf(PS2_SYSTEM, DREAMCAST_SYSTEM)

/**
 * The layout of [system] for the game whose saves are named [saveBaseName]; null when its emulator keeps its saves in the save RAM
 * (ADR 046). [card]: only the consoles of [MEMORY_CARD_SYSTEMS].
 */
internal fun saveDataLayoutOf(
    system: String,
    saveBaseName: String,
    card: MemoryCardChoice,
): SaveDataLayout? =
    when (system) {
        PSP_SYSTEM -> PspSaveData
        GAMECUBE_SYSTEM -> GameCubeSaveData
        THREE_DS_SYSTEM -> ThreeDsSaveData
        PS2_SYSTEM -> ps2SaveDataOf(saveBaseName, card)
        DREAMCAST_SYSTEM -> dreamcastSaveDataOf(saveBaseName, card)
        else -> null
    }

/** A PSP save is a folder of files, named by a code, in the `PSP/SAVEDATA` of a memory stick. */
internal object PspSaveData : SaveDataLayout {
    override val system = PSP_SYSTEM
    override val recordName = "psp-saves.txt"
    override val settleMillis = 0L

    override fun inSaveFolder(systemFolder: Folder): Folder = saveDataFolder(systemFolder)

    override fun inCoreSaves(coreSaves: Folder): Folder = saveDataFolder(coreSaves)

    override fun stored(root: Folder): Map<String, StoredSave> = storedSaves(root)

    override fun read(
        root: Folder,
        name: String,
    ): SaveFiles? = readSaveFiles(root, name)

    override fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    ) = writeSaveFiles(root, name, save)

    override fun isWhole(save: SaveFiles): Boolean = true
}

private val GAMECUBE_REGIONS = listOf("USA", "EUR", "JAP")
private const val CARD_FOLDER = "Card A"
private const val GCI_EXTENSION = ".gci"

/** No region holds it. */
private const val REGION_SEPARATOR = "_"

private const val GCI_HEADER_SIZE = 64
private const val GCI_BLOCK_COUNT_OFFSET = 56
private const val GCI_BLOCK_SIZE = 8192

private class CardSave(
    val region: String,
    val file: String,
)

/** A name of a file of a card: only a plain `.gci`, never a deleted, scratch or conflict copy. */
private fun isCardFile(name: String): Boolean =
    name.length > GCI_EXTENSION.length &&
        name.endsWith(GCI_EXTENSION) &&
        '/' !in name &&
        !name.startsWith(SCRATCH_PREFIX) &&
        !name.contains(CONFLICT_MARK)

private fun cardSaveName(
    region: String,
    file: String,
): String = region + REGION_SEPARATOR + file

/** The region and file a save [name] stands for; null when it is neither. */
private fun parseCardSaveName(name: String): CardSave? {
    for (region in GAMECUBE_REGIONS) {
        val file = name.removePrefix(region + REGION_SEPARATOR)
        if (file != name && isCardFile(file)) {
            return CardSave(region, file)
        }
    }
    return null
}

private fun cardOf(
    root: Folder,
    region: String,
    create: Boolean,
): Folder? = root.subfolder(region, create)?.subfolder(CARD_FOLDER, create)

/**
 * A GameCube save is one `.gci` file of the memory card A of a region, in `GC/<region>/Card A`, as Dolphin keeps them and
 * other emulators read them. Its name is the region and the file name, `USA_01-GLME-save.gci`, which holds no `/`.
 */
internal object GameCubeSaveData : SaveDataLayout {
    override val system = GAMECUBE_SYSTEM
    override val recordName = "gamecube-saves.txt"

    // Dolphin writes the files of a card one second after the game's last block write (GCMemcardDirectory::FlushThread).
    override val settleMillis = 1_500L

    override fun inSaveFolder(systemFolder: Folder): Folder = subfolderOf(systemFolder, "GC")

    override fun inCoreSaves(coreSaves: Folder): Folder = subfolderOf(subfolderOf(coreSaves, "User"), "GC")

    private fun subfolderOf(
        parent: Folder,
        name: String,
    ): Folder {
        val folder = parent.subfolder(name, create = true)
        if (folder == null) {
            throw IOException("Cannot create the GameCube save folder $name")
        }
        return folder
    }

    override fun stored(root: Folder): Map<String, StoredSave> {
        val saves = mutableMapOf<String, StoredSave>()
        for (region in GAMECUBE_REGIONS) {
            val card = cardOf(root, region, create = false)
            if (card == null) {
                continue
            }
            for (entry in card.entries().filter { isCardFile(it.name) }) {
                saves[cardSaveName(region, entry.name)] = StoredSave(card, listOf(entry))
            }
        }
        return saves
    }

    override fun read(
        root: Folder,
        name: String,
    ): SaveFiles? {
        val save = parseCardSaveName(name)
        if (save == null) {
            return null
        }
        val card = cardOf(root, save.region, create = false)
        val entry = card?.find(save.file)
        if (card == null || entry == null) {
            return null
        }
        return mapOf(save.file to card.read(entry))
    }

    override fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    ) {
        val target = parseCardSaveName(name)
        if (target == null) {
            throw IOException("Not a GameCube save name: $name")
        }
        if (save == null) {
            remove(root, target)
            return
        }
        val bytes = save[target.file]
        if (save.size != 1 || bytes == null) {
            throw IOException("The GameCube save $name must be the one file ${target.file}")
        }
        val card = cardOf(root, target.region, create = true)
        if (card == null) {
            throw IOException("Cannot create the GameCube card folder of ${target.region}")
        }
        val written = writeSave(card, target.file, bytes)
        if (written is SaveWrite.Failed) {
            throw IOException("Cannot write ${target.file} of the GameCube save $name", written.cause)
        }
    }

    private fun remove(
        root: Folder,
        save: CardSave,
    ) {
        val card = cardOf(root, save.region, create = false)
        val entry = card?.find(save.file)
        if (card != null && entry != null) {
            card.delete(entry)
        }
    }

    override fun isWhole(save: SaveFiles): Boolean {
        val bytes = save.values.singleOrNull()
        if (bytes == null || bytes.size < GCI_HEADER_SIZE) {
            return false
        }
        val blocks = ByteBuffer.wrap(bytes, GCI_BLOCK_COUNT_OFFSET, Short.SIZE_BYTES).short.toInt() and 0xFFFF
        return bytes.size == GCI_HEADER_SIZE + blocks * GCI_BLOCK_SIZE
    }
}
