package ph.gov.philrice.ocrreader.ui.result

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.ui.theme.OcrReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultScreen(
    text: String,
    image: Bitmap?,
    busy: Boolean,
    error: String?,
    onTextChange: (String) -> Unit,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.copied)
    val shareFailedMessage = stringResource(R.string.share_failed)
    val imageBitmap = remember(image) { image?.asImageBitmap() }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.recognized_text)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText(context.getString(R.string.app_name), text),
                            )
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                            }
                        },
                        enabled = text.isNotBlank() && !busy,
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy))
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            val chooser = Intent.createChooser(
                                intent,
                                context.getString(R.string.share_chooser),
                            )
                            val started = runCatching { context.startActivity(chooser) }.isSuccess
                            if (!started) {
                                scope.launch { snackbarHostState.showSnackbar(shareFailedMessage) }
                            }
                        },
                        enabled = text.isNotBlank() && !busy,
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share))
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val wide = maxWidth >= 700.dp
            val imageMax = (maxHeight * 0.32f).coerceIn(140.dp, 280.dp)
            if (wide) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1100.dp)
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (imageBitmap != null) {
                        PageImage(
                            bitmap = imageBitmap,
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxHeight(),
                        )
                    }
                    ReaderColumn(
                        text = text,
                        image = null,
                        imageMax = imageMax,
                        busy = busy,
                        error = error,
                        onTextChange = onTextChange,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                ReaderColumn(
                    text = text,
                    image = imageBitmap,
                    imageMax = imageMax,
                    busy = busy,
                    error = error,
                    onTextChange = onTextChange,
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ReaderColumn(
    text: String,
    image: androidx.compose.ui.graphics.ImageBitmap?,
    imageMax: androidx.compose.ui.unit.Dp,
    busy: Boolean,
    error: String?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = if (text.isEmpty()) 0 else text.lines().size
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (image != null) {
            PageImage(
                bitmap = image,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = imageMax),
            )
        }
        if (busy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(text = stringResource(R.string.reading))
            }
        }
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            text = stringResource(R.string.text_stats, text.length, lines),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            enabled = !busy,
            textStyle = TextStyle(
                fontSize = 18.sp,
                lineHeight = 28.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            placeholder = {
                if (!busy) {
                    Text(text = stringResource(R.string.no_text_placeholder))
                }
            },
            shape = RoundedCornerShape(16.dp),
        )
    }
}

@Composable
private fun PageImage(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = stringResource(R.string.captured_page),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, widthDp = 840, heightDp = 600)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 360, heightDp = 760)
@Composable
private fun ResultPreview() {
    OcrReaderTheme {
        ResultScreen(
            text = "NSIC Rc 222\nGermination 96%",
            image = null,
            busy = false,
            error = null,
            onTextChange = {},
            onBack = {},
            onDelete = {},
        )
    }
}
