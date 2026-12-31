package dev.neolao.omniretro.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.settings.FolderRole
import dev.neolao.omniretro.settings.rememberFolderPicker
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.BusyDialog
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.startFocus

/** The installation of a newer companion, over the library or the page of the game; nothing while there is none. */
@Composable
fun CompanionInstallDialog(
    install: CompanionInstall?,
    companions: CompanionsSource,
) {
    val folderPicker = rememberFolderPicker(companions::folderPicked)
    when (install) {
        null -> Unit
        is CompanionInstall.FolderNeeded ->
            FolderDialog(
                onChoose = { folderPicker.launch(FolderRole.Rom, install.romFolder) },
                onCancel = companions::dismissInstall,
            )
        CompanionInstall.Running -> BusyDialog(stringResource(R.string.companion_update_installing))
        is CompanionInstall.Done ->
            NoticeDialog(
                stringResource(R.string.companion_update_done, install.version.toString()),
                companions::dismissInstall,
            )
        is CompanionInstall.Failed -> FailedDialog(install, companions::dismissInstall)
    }
}

@Composable
private fun FolderDialog(
    onChoose: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.companion_update_folder_title)) },
        text = { Text(stringResource(R.string.companion_update_folder_message)) },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onChoose, modifier = Modifier.startFocus()) {
                Text(stringResource(R.string.companion_update_folder_choose))
            }
        },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onCancel) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

@Composable
private fun FailedDialog(
    failed: CompanionInstall.Failed,
    onClose: () -> Unit,
) {
    val message = stringResource(failureText(failed.reason))
    val page = failed.page
    if (page == null) {
        NoticeDialog(message, onClose)
        return
    }
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        text = { Text(message) },
        confirmButton = {
            AppButton(
                ButtonKind.Text,
                onClick = {
                    onClose()
                    openPage(context, page)
                },
            ) { Text(stringResource(R.string.companion_update_open_page)) }
        },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onClose, modifier = Modifier.startFocus()) {
                Text(stringResource(R.string.close))
            }
        },
    )
}

private fun failureText(reason: CompanionFailure): Int =
    when (reason) {
        CompanionFailure.NotDownloaded -> R.string.companion_update_not_downloaded
        CompanionFailure.Unusable -> R.string.companion_update_unusable
        CompanionFailure.NeedsNewerApp -> R.string.companion_update_needs_app
        CompanionFailure.OtherFolder -> R.string.companion_update_other_folder
        CompanionFailure.NoWriteAccess -> R.string.companion_update_no_access
        CompanionFailure.NotWritten -> R.string.companion_update_not_written
        CompanionFailure.Changed -> R.string.companion_update_changed
    }

private fun openPage(
    context: Context,
    page: String,
) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.reports_no_browser, Toast.LENGTH_LONG).show()
    }
}
