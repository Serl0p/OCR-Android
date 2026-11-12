package ph.gov.philrice.ocrreader.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.camera.CameraStart
import ph.gov.philrice.ocrreader.camera.DocumentCamera
import ph.gov.philrice.ocrreader.ui.findActivity

private sealed interface CameraPhase {
    data object Starting : CameraPhase
    data class Ready(val torchAvailable: Boolean, val frontFacing: Boolean) : CameraPhase
    data object NoCamera : CameraPhase
    data object Failed : CameraPhase
}

@Composable
internal fun CameraScreen(
    onClose: () -> Unit,
    onCaptured: (Uri) -> Unit,
    onChooseImage: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    var hasPermission by remember {
        mutableStateOf(hasCameraPermission(context))
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        asked = true
        hasPermission = granted
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasCameraPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showPreview = hasHardware && hasPermission
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (showPreview) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        if (!hasHardware) {
            Notice(
                title = stringResource(R.string.camera_unavailable_title),
                body = stringResource(R.string.camera_unavailable_body),
                primary = stringResource(R.string.choose_image) to onChooseImage,
            )
        } else if (!hasPermission) {
            val permanentDeny = asked &&
                context.findActivity()?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
            Notice(
                title = stringResource(R.string.camera_permission_title),
                body = stringResource(R.string.camera_permission_body),
                primary = if (permanentDeny) {
                    stringResource(R.string.open_settings) to {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                        runCatching { context.startActivity(intent) }
                    }
                } else {
                    stringResource(R.string.grant_camera) to {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                secondary = stringResource(R.string.choose_image) to onChooseImage,
            )
        } else {
            CameraPreview(
                onCaptured = onCaptured,
                onChooseImage = onChooseImage,
            )
        }
        CloseButton(onClose = onClose)
    }
}

@Composable
private fun CameraPreview(
    onCaptured: (Uri) -> Unit,
    onChooseImage: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val camera = remember { DocumentCamera(context.applicationContext) }
    val previewView = remember {
        PreviewView(context).apply {
            // TextureView path. Some devices draw a black preview with SurfaceView.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    var attempt by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf<CameraPhase>(CameraPhase.Starting) }
    var torchOn by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf<Offset?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var zoomSpan by remember { mutableStateOf(1f..1f) }

    DisposableEffect(camera) {
        onDispose { camera.shutdown() }
    }
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (previousStatus != null) controller.isAppearanceLightStatusBars = previousStatus
            if (previousNavigation != null) controller.isAppearanceLightNavigationBars = previousNavigation
        }
    }
    LaunchedEffect(focus) {
        if (focus != null) {
            kotlinx.coroutines.delay(900)
            focus = null
        }
    }
    LaunchedEffect(previewView, attempt) {
        camera.onZoomChanged = { min, max, ratio ->
            zoomSpan = min..max
            zoom = ratio
        }
        camera.onFocusPoint = { x, y -> focus = Offset(x, y) }
        phase = CameraPhase.Starting
        torchOn = false
        phase = when (val result = camera.bind(lifecycleOwner, previewView)) {
            is CameraStart.Ready -> CameraPhase.Ready(result.torchAvailable, result.frontFacing)
            CameraStart.NoCamera -> CameraPhase.NoCamera
            CameraStart.Failed -> CameraPhase.Failed
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { _ -> previewView },
            modifier = Modifier.fillMaxSize(),
        )
        val point = focus
        if (point != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (point.x - 24.dp.toPx()).roundToInt(),
                            (point.y - 24.dp.toPx()).roundToInt(),
                        )
                    }
                    .size(48.dp)
                    .border(2.dp, Color.White, CircleShape),
            )
        }
        when (val current = phase) {
            CameraPhase.Starting -> {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .semantics { contentDescription = context.getString(R.string.starting_camera) },
                    color = Color.White,
                )
            }

            is CameraPhase.Ready -> {
                val zoomEnabled = zoomSpan.endInclusive > zoomSpan.start + 0.05f
                CameraChrome(
                    frontFacing = current.frontFacing,
                    torchAvailable = current.torchAvailable,
                    torchOn = torchOn,
                    shutterEnabled = !capturing,
                    zoomEnabled = zoomEnabled,
                    zoomSpan = zoomSpan,
                    zoom = zoom.coerceIn(zoomSpan.start, zoomSpan.endInclusive),
                    captureError = captureError,
                    onTorch = {
                        val next = !torchOn
                        if (camera.setTorch(next)) torchOn = next
                    },
                    onShutter = {
                        if (capturing) return@CameraChrome
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            capturing = true
                            captureError = null
                            try {
                                onCaptured(camera.takePicture())
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                captureError = context.getString(R.string.capture_failed)
                            } finally {
                                capturing = false
                            }
                        }
                    },
                    onChooseImage = onChooseImage,
                    onZoom = { next ->
                        zoom = next
                        camera.setZoom(next)
                    },
                )
            }

            CameraPhase.NoCamera -> Notice(
                title = stringResource(R.string.camera_unavailable_title),
                body = stringResource(R.string.camera_unavailable_body),
                primary = stringResource(R.string.choose_image) to onChooseImage,
                onDarkScrim = true,
            )

            CameraPhase.Failed -> Notice(
                title = stringResource(R.string.camera_failed_title),
                body = stringResource(R.string.camera_failed_body),
                primary = stringResource(R.string.try_again) to { attempt += 1 },
                secondary = stringResource(R.string.choose_image) to onChooseImage,
                onDarkScrim = true,
            )
        }
    }
}

@Composable
private fun CameraChrome(
    frontFacing: Boolean,
    torchAvailable: Boolean,
    torchOn: Boolean,
    shutterEnabled: Boolean,
    zoomEnabled: Boolean,
    zoomSpan: ClosedFloatingPointRange<Float>,
    zoom: Float,
    captureError: String?,
    onTorch: () -> Unit,
    onShutter: () -> Unit,
    onChooseImage: () -> Unit,
    onZoom: (Float) -> Unit,
) {
    val zoomLabel = stringResource(R.string.zoom)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val hint = if (frontFacing) {
            stringResource(R.string.camera_hint) + " " + stringResource(R.string.using_front_camera)
        } else {
            stringResource(R.string.camera_hint)
        }
        Text(
            text = hint,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(start = 72.dp, end = 72.dp, top = 12.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        if (wide) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                    )
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (captureError != null) {
                    Text(
                        text = captureError,
                        color = Color.White,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                TorchSlot(torchAvailable, torchOn, onTorch)
                ShutterButton(shutterEnabled, onShutter)
                GalleryButton(onChooseImage)
            }
            if (zoomEnabled) {
                Slider(
                    value = zoom,
                    onValueChange = onZoom,
                    valueRange = zoomSpan,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.45f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(bottom = 12.dp)
                        .semantics { contentDescription = zoomLabel },
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(bottom = 18.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (captureError != null) {
                    Text(
                        text = captureError,
                        color = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (zoomEnabled) {
                    Slider(
                        value = zoom,
                        onValueChange = onZoom,
                        valueRange = zoomSpan,
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .semantics { contentDescription = zoomLabel },
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    GalleryButton(onChooseImage)
                    ShutterButton(shutterEnabled, onShutter)
                    TorchSlot(torchAvailable, torchOn, onTorch)
                }
            }
        }
    }
}

@Composable
private fun TorchSlot(available: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        if (available) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (enabled) Icons.Filled.FlashOff else Icons.Filled.FlashOn,
                    contentDescription = stringResource(
                        if (enabled) R.string.cd_torch_off else R.string.cd_torch_on,
                    ),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun GalleryButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            Icons.Filled.PhotoLibrary,
            contentDescription = stringResource(R.string.cd_choose_image),
            tint = Color.White,
        )
    }
}

@Composable
private fun ShutterButton(enabled: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.cd_take_photo)
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .border(4.dp, Color.White, CircleShape)
            .padding(8.dp)
            .background(if (enabled) Color.White else Color.White.copy(alpha = 0.45f), CircleShape),
    )
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    IconButton(
        onClick = onClose,
        modifier = Modifier
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start),
            )
            .padding(8.dp)
            .background(Color.Black.copy(alpha = 0.45f), CircleShape),
    ) {
        Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_close),
            tint = Color.White,
        )
    }
}

@Composable
private fun Notice(
    title: String,
    body: String,
    primary: Pair<String, () -> Unit>,
    secondary: Pair<String, () -> Unit>? = null,
    onDarkScrim: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (onDarkScrim) {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                } else {
                    Color.Transparent
                },
            )
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 24.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.size(24.dp))
        Button(
            onClick = primary.second,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(text = primary.first)
        }
        if (secondary != null) {
            Spacer(modifier = Modifier.size(12.dp))
            OutlinedButton(
                onClick = secondary.second,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(text = secondary.first)
            }
        }
    }
}

private fun hasCameraPermission(context: android.content.Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
}
