package dev.neolao.omniretro.folder

/** The modes the contract of `ContentProvider.openFile` names. */
private val OPEN_MODES = setOf("r", "w", "wt", "wa", "rw", "rwt")

/** Whether Android defines [mode]: another one ("rt") would empty a file its caller may only read. */
fun isOpenMode(mode: String): Boolean = mode in OPEN_MODES
