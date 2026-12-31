package dev.neolao.omniretro.folder

/** Whether [name], given by another app or read in a file, names something directly inside a folder and nothing outside it. */
fun isSafeName(name: String): Boolean =
    name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\u0000' !in name
