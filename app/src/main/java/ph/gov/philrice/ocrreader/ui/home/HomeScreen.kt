package ph.gov.philrice.ocrreader.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.data.ScanRecord
import ph.gov.philrice.ocrreader.data.scanTitle
import ph.gov.philrice.ocrreader.ocr.OcrEngineId
import ph.gov.philrice.ocrreader.ui.theme.OcrReaderTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun HomeScreen(
    history: List<ScanRecord>,
    engine: OcrEngineId,
    engineDetail: String?,
    onSelectEngine: (OcrEngineId) -> Unit,
    onScan: () -> Unit,
    onChooseImage: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = if (query.isBlank()) {
        history
    } else {
        history.filter { it.text.contains(query.trim(), ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.engine_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OcrEngineId.entries.forEach { id ->
                            FilterChip(
                                selected = id == engine,
                                onClick = { onSelectEngine(id) },
                                label = { Text(text = engineName(id)) },
                            )
                        }
                    }
                    if (!engineDetail.isNullOrBlank()) {
                        Text(
                            text = engineDetail,
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    Button(
                        onClick = onScan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(text = stringResource(R.string.scan_with_camera))
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onChooseImage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(text = stringResource(R.string.choose_image))
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.offline_latin),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (history.size >= 4) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(text = stringResource(R.string.search_scans)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.clear_search),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.recent_scans),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyHistory(searching = query.isNotBlank())
                    }
                } else {
                    items(filtered, key = { it.id }) { record ->
                        ScanRow(
                            record = record,
                            onOpen = { onOpen(record.id) },
                            onDelete = { onDelete(record.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistory(searching: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(if (searching) R.string.no_search_results else R.string.no_scans),
            style = MaterialTheme.typography.titleMedium,
        )
        if (!searching) {
            Text(
                text = stringResource(R.string.no_scans_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScanRow(
    record: ScanRecord,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val title = scanTitle(record.text).ifEmpty { stringResource(R.string.no_text_title) }
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatScanTime(record.createdAtEpochMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete_item),
                )
            }
        }
    }
}

@Composable
private fun engineName(id: OcrEngineId): String {
    return stringResource(
        when (id) {
            OcrEngineId.ML_KIT -> R.string.engine_ml_kit
            OcrEngineId.TESSERACT -> R.string.engine_tesseract
            OcrEngineId.PADDLE -> R.string.engine_paddle
            OcrEngineId.RAPID -> R.string.engine_rapid
        },
    )
}

private fun formatScanTime(epochMillis: Long): String {
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMillis))
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, widthDp = 840, heightDp = 600)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 360, heightDp = 760)
@Composable
private fun HomePreview() {
    OcrReaderTheme {
        HomeScreen(
            history = listOf(
                ScanRecord(
                    id = "11111111-1111-1111-1111-111111111111",
                    createdAtEpochMillis = 1_700_000_000_000,
                    text = "Rice seed lot\nNSIC Rc 222",
                ),
            ),
            engine = OcrEngineId.ML_KIT,
            engineDetail = null,
            onSelectEngine = {},
            onScan = {},
            onChooseImage = {},
            onOpen = {},
            onDelete = {},
        )
    }
}
