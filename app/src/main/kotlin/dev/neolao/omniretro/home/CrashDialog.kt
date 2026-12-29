package dev.neolao.omniretro.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.startFocus

/**
 * Shown when the game screen died without closing; leaving the dialog goes back to the library. [onViewReport] is null
 * until the crash report is written.
 */
@Composable
fun CrashDialog(
    gameName: String,
    onRestart: () -> Unit,
    onDismiss: () -> Unit,
    onViewReport: (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.crash_message, gameName))
                if (onViewReport != null) {
                    AppButton(ButtonKind.Secondary, onClick = onViewReport, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.crash_view_report))
                    }
                }
            }
        },
        confirmButton = {
            AppButton(
                ButtonKind.Text,
                onClick = onRestart,
                modifier = Modifier.startFocus(),
            ) { Text(stringResource(R.string.crash_restart)) }
        },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss) { Text(stringResource(R.string.crash_back_to_library)) }
        },
    )
}
