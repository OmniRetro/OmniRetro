package dev.neolao.omniretro.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.report.ReportFiles
import dev.neolao.omniretro.report.reportsDirOf
import dev.neolao.omniretro.ui.ListRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ReportsSection(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val files = ReportFiles(reportsDirOf(LocalContext.current.filesDir))
    var count by remember { mutableStateOf<Int?>(null) }
    // A game of the other process may have written one while the settings were away.
    RefreshOnResume(rememberCoroutineScope()) { count = withContext(Dispatchers.IO) { files.list().size } }
    ListRow(
        label = stringResource(R.string.settings_reports),
        supporting = countText(count),
        showChevron = true,
        modifier = modifier,
        onClick = onOpen,
    )
}

@Composable
private fun countText(count: Int?): String? {
    if (count == null) {
        return null
    }
    if (count == 0) {
        return stringResource(R.string.settings_reports_none)
    }
    return pluralStringResource(R.plurals.settings_reports_count, count, count)
}
