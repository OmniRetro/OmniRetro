package dev.neolao.omniretro.game

import android.app.ActivityManager
import android.content.Context

/** The end of the name of the process the game screen runs in, as the manifest gives it. */
const val GAME_PROCESS = ":game"

/** Whether a game is open, on screen or behind another app: its process ends with it. */
fun gameProcessRunning(context: Context): Boolean {
    val processes = context.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty()
    return processes.any { it.processName.endsWith(GAME_PROCESS) }
}
