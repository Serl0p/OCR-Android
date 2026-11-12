package ph.gov.philrice.ocrreader.ui.form

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.ocr.SeedField
import ph.gov.philrice.ocrreader.ocr.SeedTag
import ph.gov.philrice.ocrreader.ui.theme.OcrReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeedTagFormScreen(
    tag: SeedTag,
    image: Bitmap?,
    error: String?,
    onFieldChange: (SeedField, String) -> Unit,
    onBack: () -> Unit,
) {
    val imageBitmap = remember(image) { image?.asImageBitmap() }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.seed_form_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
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
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.seed_form_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (imageBitmap != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        ),
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = stringResource(R.string.captured_page),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        )
                    }
                }
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                SeedField.entries.forEach { field ->
                    TagField(
                        label = stringResource(field.labelRes()),
                        value = tag.value(field),
                        singleLine = field != SeedField.ADDRESS,
                        onValueChange = { onFieldChange(field, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TagField(
    label: String,
    value: String,
    singleLine: Boolean,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RoundedCornerShape(16.dp),
    )
}

private fun SeedField.labelRes(): Int {
    return when (this) {
        SeedField.SEED_CLASS -> R.string.field_seed_class
        SeedField.VARIETY -> R.string.field_variety
        SeedField.LABORATORY_NO -> R.string.field_laboratory_no
        SeedField.LOT_NO -> R.string.field_lot_no
        SeedField.SEED_GROWER -> R.string.field_seed_grower
        SeedField.ADDRESS -> R.string.field_address
        SeedField.PURE_SEED -> R.string.field_pure_seed
        SeedField.INERT_MATTER -> R.string.field_inert_matter
        SeedField.OTHER_VARIETIES -> R.string.field_other_varieties
        SeedField.WEED_SEED -> R.string.field_weed_seed
        SeedField.OTHER_CROP_SEED -> R.string.field_other_crop_seed
        SeedField.GERMINATION -> R.string.field_germination
        SeedField.MOISTURE -> R.string.field_moisture
        SeedField.DATE_TEST_COMPLETED -> R.string.field_date_test_completed
        SeedField.DATE_HARVESTED -> R.string.field_date_harvested
        SeedField.SEED_INSPECTOR -> R.string.field_seed_inspector
        SeedField.WEIGHT -> R.string.field_weight
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 360, heightDp = 760)
@Composable
private fun SeedTagFormPreview() {
    OcrReaderTheme {
        SeedTagFormScreen(
            tag = SeedTag(
                mapOf(
                    SeedField.SEED_CLASS to "Certified Seed",
                    SeedField.VARIETY to "NSIC Rc160",
                    SeedField.PURE_SEED to "99.9",
                ),
            ),
            image = null,
            error = null,
            onFieldChange = { _, _ -> },
            onBack = {},
        )
    }
}
