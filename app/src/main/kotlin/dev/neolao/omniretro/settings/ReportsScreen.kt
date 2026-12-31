package dev.neolao.omniretro.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.folder.isFromProvider
import dev.neolao.omniretro.report.ReportEntry
import dev.neolao.omniretro.report.ReportFiles
import dev.neolao.omniretro.report.ReportKind
import dev.neolao.omniretro.report.issueUrl
import dev.neolao.omniretro.report.reportsDirOf
import dev.neolao.omniretro.sharedFileUri
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.FOCUS_RING_ROOM
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.StatusKind
import dev.neolao.omniretro.ui.StatusLine
import dev.neolao.omniretro.ui.focusRing
import dev.neolao.omniretro.ui.readingWidth
import dev.neolao.omniretro.ui.startFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

// The text is cut in blocks that take the focus one by one: a gamepad scrolls the page by moving down them.
private const val LINES_PER_BLOCK = 12

/** The performance and crash reports, newest first; one opens to be read, shared, copied, sent to an issue or deleted. */
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val files = ReportFiles(reportsDirOf(LocalContext.current.filesDir))
    var entries by remember { mutableStateOf<List<ReportEntry>?>(null) }
    var opened by remember { mutableStateOf<ReportEntry?>(null) }
    var lastOpened by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val reload: suspend () -> Unit = { entries = withContext(Dispatchers.IO) { files.list() } }
    RefreshOnResume(scope, reload)
    val report = opened
    if (report != null) {
        ReportDetailScreen(
            report,
            files,
            onBack = {
                opened = null
                scope.launch { reload() }
            },
            modifier,
        )
        return
    }
    BackHandler(onBack = onBack)
    val listed = entries
    Column(modifier.verticalScroll(rememberScrollState())) {
        Column(Modifier.readingWidth()) {
            ScreenHeader(stringResource(R.string.settings_reports), onBack = onBack)
            // Back from a report, the focus returns to its row.
            Column(
                Modifier
                    .padding(horizontal = FOCUS_RING_ROOM)
                    .startFocus(key = listed?.size, enabled = lastOpened == null),
            ) {
                if (listed != null && listed.isEmpty()) {
                    GroupNote(stringResource(R.string.reports_empty))
                }
                for (entry in listed.orEmpty()) {
                    ListRow(
                        label = entry.title,
                        supporting = supportingText(entry),
                        showChevron = true,
                        modifier = Modifier.startFocus(enabled = entry.name == lastOpened),
                        onClick = {
                            lastOpened = entry.name
                            opened = entry
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** The kind of the report and its date, as a row says them; the date alone for a file that is not ours. */
@Composable
private fun supportingText(entry: ReportEntry): String? {
    val date = entry.date
    if (date == null) {
        return null
    }
    if (entry.kind == ReportKind.CRASH) {
        return stringResource(R.string.reports_row_supporting, stringResource(R.string.reports_kind_crash), date)
    }
    return stringResource(R.string.reports_row_supporting, stringResource(R.string.reports_kind_performance), date)
}

/** One report opened on its own, in place of the library. */
@Composable
fun ReportPage(
    fileName: String,
    onBack: () -> Unit,
) {
    val files = ReportFiles(reportsDirOf(LocalContext.current.filesDir))
    var entry by remember { mutableStateOf<ReportEntry?>(null) }
    LaunchedEffect(fileName) {
        val found = withContext(Dispatchers.IO) { files.list().firstOrNull { it.name == fileName } }
        if (found == null) {
            onBack()
        } else {
            entry = found
        }
    }
    val shown = entry
    Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
        BackHandler(onBack = onBack)
        if (shown != null) {
            ReportDetailScreen(shown, files, onBack = onBack)
        }
    }
}

@Composable
private fun ReportDetailScreen(
    entry: ReportEntry,
    files: ReportFiles,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf<String?>(null) }
    var read by remember { mutableStateOf(false) }
    LaunchedEffect(entry.name) {
        text = withContext(Dispatchers.IO) { files.read(entry.name) }
        read = true
    }
    BackHandler(onBack = onBack)
    Column(modifier.verticalScroll(rememberScrollState())) {
        Column(Modifier.readingWidth()) {
            ScreenHeader(entry.title, onBack = onBack)
            val shown = text
            if (read && shown == null) {
                StatusLine(
                    StatusKind.Warning,
                    stringResource(R.string.reports_unreadable),
                    Modifier.padding(horizontal = 16.dp),
                )
            }
            if (shown != null) {
                // Not around the text: with a touch screen it would take the focus, and the page would open scrolled down to it.
                Column(Modifier.startFocus(key = entry.name)) {
                    ReportActions(entry, files, shown, onGone = onBack)
                }
                ReportText(shown)
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ReportActions(
    entry: ReportEntry,
    files: ReportFiles,
    text: String,
    onGone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickerAvailable = rememberIsSystemPickerAvailable()
    var message by remember { mutableStateOf<Pair<StatusKind, String>?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val copyPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { writeCopy(context, uri, text) }
                    message = copyMessage(context, saved)
                }
            }
        }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppButton(ButtonKind.Secondary, { share(context, files, entry.name) }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.reports_share))
        }
        if (pickerAvailable) {
            AppButton(ButtonKind.Secondary, { copyPicker.launch(entry.name) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reports_save_copy))
            }
        }
        AppButton(
            ButtonKind.Secondary,
            { message = openIssue(context, issueUrl(entry.name, text)) },
            Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.reports_open_issue)) }
        GroupNote(stringResource(R.string.reports_issue_explanation))
        AppButton(ButtonKind.Destructive, { deleting = true }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.reports_delete))
        }
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            message?.let { (kind, line) -> StatusLine(kind, line) }
        }
    }
    if (deleting) {
        DeleteDialog(
            onDismiss = { deleting = false },
            onConfirm = {
                deleting = false
                scope.launch {
                    val deleted = withContext(Dispatchers.IO) { files.delete(entry.name) }
                    if (deleted) {
                        onGone()
                    } else {
                        message = StatusKind.Error to context.getString(R.string.reports_delete_failed)
                    }
                }
            },
        )
    }
}

@Composable
private fun ReportText(text: String) {
    SelectionContainer {
        Column(Modifier.padding(horizontal = 8.dp)) {
            for (block in text.trimEnd().lines().chunked(LINES_PER_BLOCK)) {
                Text(
                    block.joinToString("\n"),
                    Modifier
                        .fillMaxWidth()
                        .focusRing(MaterialTheme.shapes.small)
                        .focusable()
                        .padding(8.dp),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun DeleteDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    // Cancel is the dismiss button and Delete the confirm one: focus starts on Cancel.
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reports_delete_title)) },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss, modifier = Modifier.focusRequester(cancelFocus)) {
                Text(stringResource(R.string.settings_cancel))
            }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onConfirm) { Text(stringResource(R.string.reports_delete)) }
        },
    )
    LaunchedEffect(Unit) { cancelFocus.requestFocus() }
}

private fun share(
    context: Context,
    files: ReportFiles,
    name: String,
) {
    val file = files.fileOf(name)
    if (file == null) {
        return
    }
    val uri = sharedFileUri(context, file)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.reports_share)))
}

/** Opens the issue page; the answer is the message to show when no app can open it, null otherwise. */
private fun openIssue(
    context: Context,
    url: String,
): Pair<StatusKind, String>? {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        return StatusKind.Warning to context.getString(R.string.reports_no_browser)
    }
    return null
}

private fun writeCopy(
    context: Context,
    uri: Uri,
    text: String,
): Boolean {
    if (!isFromProvider(uri)) {
        return false
    }
    try {
        val output = context.contentResolver.openOutputStream(uri) ?: return false
        output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    } catch (_: IOException) {
        return false
    }
    return true
}

private fun copyMessage(
    context: Context,
    saved: Boolean,
): Pair<StatusKind, String> {
    if (saved) {
        return StatusKind.Success to context.getString(R.string.reports_copy_saved)
    }
    return StatusKind.Error to context.getString(R.string.reports_copy_failed)
}
