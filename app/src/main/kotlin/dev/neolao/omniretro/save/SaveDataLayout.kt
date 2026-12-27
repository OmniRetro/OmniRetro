package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.rom.GAMECUBE_SYSTEM
import dev.neolao.omniretro.rom.PS2_SYSTEM
import dev.neolao.omniretro.rom.PSP_SYSTEM
import java.io.File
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

    /** False for a save the emulator may be writing, or was killed writing: it is neither copied nor taken for a change. */
    fun isWhole(save: SaveFiles): Boolean
}

/** The layout of [system] for the game whose saves are named [saveBaseName]; null when its emulator keeps its saves in the save RAM (ADR 046). */
internal fun saveDataLayoutOf(
    system: String,
    saveBaseName: String,
): SaveDataLayout? =
    when (system) {
        PSP_SYSTEM -> PspSaveData
        GAMECUBE_SYSTEM -> GameCubeSaveData
        PS2_SYSTEM -> Ps2SaveData(saveBaseName)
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

private const val PS2_CARD_EXTENSION = ".ps2"
private const val PS2_CARD_MARK = "Sony PS2 Memory Card Format "
private const val PS2_CARD_SECTOR_BYTES = 528

/** A formatted card of 8 MB: 16384 pages of 528 bytes. */
private const val PS2_CARD_MIN_BYTES = 8_650_752

/**
 * The memory card of the PlayStation 2 game whose saves are named [saveBaseName]: one standard `.ps2` file of 8 MB, named after the game, in the save
 * folder of the system and in the `ps2` folder of the core saves. Only that card is ever read, written or recorded: the
 * cards weigh 8 MB each. Its name is the save name and the one file of the save.
 */
internal data class Ps2SaveData(
    val saveBaseName: String,
) : SaveDataLayout {
    val cardName: String = saveBaseName + PS2_CARD_EXTENSION

    /** The card of the game in the folder the app gives the cores for their saves. */
    fun cardIn(coreSaves: File): File = File(File(coreSaves, PS2_SYSTEM), cardName)

    override val system = PS2_SYSTEM
    override val recordName = "ps2-$saveBaseName.txt"

    // As for the GameCube: a game writes a save in many small steps, and the player can leave between two of them.
    override val settleMillis = 1_500L

    override fun inSaveFolder(systemFolder: Folder): Folder = systemFolder

    override fun inCoreSaves(coreSaves: Folder): Folder {
        val cards = coreSaves.subfolder(PS2_SYSTEM, create = true)
        if (cards == null) {
            throw IOException("Cannot create the PlayStation 2 card folder")
        }
        return cards
    }

    override fun stored(root: Folder): Map<String, StoredSave> {
        val entry = root.find(cardName)
        if (entry == null) {
            return emptyMap()
        }
        return mapOf(cardName to StoredSave(root, listOf(entry)))
    }

    override fun read(
        root: Folder,
        name: String,
    ): SaveFiles? {
        val entry = root.find(cardName)
        if (name != cardName || entry == null) {
            return null
        }
        return mapOf(cardName to root.read(entry))
    }

    override fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    ) {
        if (name != cardName) {
            throw IOException("Not the memory card of $saveBaseName: $name")
        }
        if (save == null) {
            root.find(cardName)?.let { root.delete(it) }
            return
        }
        val bytes = save[cardName]
        if (save.size != 1 || bytes == null) {
            throw IOException("The memory card of $saveBaseName must be the one file $cardName")
        }
        val written = writeSave(root, cardName, bytes)
        if (written is SaveWrite.Failed) {
            throw IOException("Cannot write the memory card of $saveBaseName", written.cause)
        }
    }

    override fun isWhole(save: SaveFiles): Boolean {
        val bytes = save.values.singleOrNull()
        if (bytes == null || bytes.size < PS2_CARD_MIN_BYTES || bytes.size % PS2_CARD_SECTOR_BYTES != 0) {
            return false
        }
        return String(bytes, 0, PS2_CARD_MARK.length, Charsets.ISO_8859_1) == PS2_CARD_MARK
    }
}
