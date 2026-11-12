package ph.gov.philrice.ocrreader.ui

import android.net.Uri
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.ui.camera.CameraScreen
import ph.gov.philrice.ocrreader.ui.form.SeedTagFormScreen
import ph.gov.philrice.ocrreader.ui.home.HomeScreen
import ph.gov.philrice.ocrreader.ui.result.ResultScreen

@Composable
internal fun OcrApp(viewModel: OcrViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) viewModel.recognize(uri, deleteSourceAfter = false)
    }
    val chooseImage = {
        pickImage.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    SideEffect {
        if (state.screen == AppScreen.Camera) return@SideEffect
        applySystemBarContrast(view, lightBars = !darkTheme)
    }

    BackHandler(enabled = state.screen != AppScreen.Home) {
        if (state.busy) viewModel.cancelReading() else viewModel.goHome()
    }

    when (state.screen) {
        AppScreen.Home -> HomeScreen(
            history = state.history,
            engine = state.engine,
            engineDetail = state.engineDetail,
            onSelectEngine = viewModel::selectEngine,
            onScan = viewModel::showCamera,
            onChooseImage = chooseImage,
            onOpen = viewModel::openScan,
            onDelete = { pendingDeleteId = it },
        )

        AppScreen.Camera -> CameraScreen(
            onClose = viewModel::goHome,
            onCaptured = { uri -> viewModel.recognize(uri, deleteSourceAfter = true) },
            onChooseImage = chooseImage,
        )

        AppScreen.Result -> ResultScreen(
            text = state.current?.text.orEmpty(),
            image = state.preview,
            busy = state.busy,
            error = state.error,
            onTextChange = viewModel::updateText,
            onBack = { if (state.busy) viewModel.cancelReading() else viewModel.goHome() },
            onDelete = state.current?.takeIf { it.persisted && !state.busy }?.let { record ->
                { pendingDeleteId = record.id }
            },
        )

        AppScreen.Form -> SeedTagFormScreen(
            tag = state.seedTag,
            image = state.preview,
            error = state.error,
            onFieldChange = viewModel::updateSeedField,
            onBack = viewModel::goHome,
        )
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(text = stringResource(R.string.delete_scan_title)) },
            text = { Text(text = stringResource(R.string.delete_scan_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteId
                        pendingDeleteId = null
                        if (id != null) viewModel.delete(id)
                    },
                ) {
                    Text(text = stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

private fun applySystemBarContrast(view: View, lightBars: Boolean) {
    val window = view.context.findActivity()?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = lightBars
    controller.isAppearanceLightNavigationBars = lightBars
}
