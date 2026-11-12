package ph.gov.philrice.ocrreader.camera

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.View
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import ph.gov.philrice.ocrreader.util.awaitResult

internal sealed interface CameraStart {
    data class Ready(
        val torchAvailable: Boolean,
        val frontFacing: Boolean,
    ) : CameraStart

    data object NoCamera : CameraStart

    data object Failed : CameraStart
}

/**
 * Still-photo camera for document capture.
 * Preview uses [PreviewView.ImplementationMode.COMPATIBLE] so devices that
 * show a black SurfaceView preview still get a picture.
 */
internal class DocumentCamera(context: Context) {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var previewView: PreviewView? = null
    private var zoomObserver: Observer<ZoomState>? = null
    private var bindId = 0

    var onZoomChanged: ((min: Float, max: Float, ratio: Float) -> Unit)? = null
    var onFocusPoint: ((x: Float, y: Float) -> Unit)? = null

    suspend fun bind(lifecycleOwner: LifecycleOwner, view: PreviewView): CameraStart {
        val ticket = bindId
        return try {
            awaitLayout(view)
            if (ticket != bindId) return CameraStart.Failed
            val cameraProvider = ProcessCameraProvider.getInstance(appContext).awaitResult()
            withContext(Dispatchers.Main.immediate) {
                if (ticket != bindId) return@withContext CameraStart.Failed
                open(cameraProvider, lifecycleOwner, view)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Camera setup failed", error)
            CameraStart.Failed
        }
    }

    fun setZoom(ratio: Float) {
        camera?.cameraControl?.setZoomRatio(ratio)
    }

    fun setTorch(enabled: Boolean): Boolean {
        val active = camera ?: return false
        if (active.cameraInfo.hasFlashUnit() != true) return false
        active.cameraControl.enableTorch(enabled)
        return true
    }

    suspend fun takePicture(): Uri {
        val capture = imageCapture ?: error("Camera is not ready")
        previewView?.let { view ->
            capture.targetRotation = displayRotation(view)
        }
        val file = File(appContext.cacheDir, "capture-${UUID.randomUUID()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        return suspendCancellableCoroutine { continuation ->
            capture.takePicture(
                options,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        if (continuation.isActive) continuation.resume(Uri.fromFile(file))
                    }

                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        if (continuation.isActive) continuation.resumeWithException(exception)
                    }
                },
            )
            continuation.invokeOnCancellation { file.delete() }
        }
    }

    fun shutdown() {
        bindId += 1
        previewView?.setOnTouchListener(null)
        zoomObserver?.let { observer ->
            camera?.cameraInfo?.zoomState?.removeObserver(observer)
        }
        zoomObserver = null
        preview?.setSurfaceProvider(null)
        runCatching { provider?.unbindAll() }
        provider = null
        preview = null
        imageCapture = null
        camera = null
        previewView = null
        onZoomChanged = null
        onFocusPoint = null
    }

    private fun open(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        view: PreviewView,
    ): CameraStart {
        zoomObserver?.let { observer ->
            camera?.cameraInfo?.zoomState?.removeObserver(observer)
        }
        zoomObserver = null
        val selector = chooseSelector(cameraProvider) ?: return CameraStart.NoCamera
        val bound = try {
            bindAttempt(cameraProvider, lifecycleOwner, selector, view, tuned = true)
        } catch (first: Exception) {
            Log.w(TAG, "Retrying camera with default settings", first)
            try {
                bindAttempt(cameraProvider, lifecycleOwner, selector, view, tuned = false)
            } catch (second: Exception) {
                Log.w(TAG, "Camera bind failed", second)
                return CameraStart.Failed
            }
        }
        provider = cameraProvider
        previewView = view
        preview = bound.preview
        imageCapture = bound.capture
        camera = bound.camera
        installTouch(view)
        watchZoom(lifecycleOwner, bound.camera)
        return CameraStart.Ready(
            torchAvailable = bound.camera.cameraInfo.hasFlashUnit() == true,
            frontFacing = isFront(selector),
        )
    }

    private fun bindAttempt(
        cameraProvider: ProcessCameraProvider,
        owner: LifecycleOwner,
        selector: CameraSelector,
        view: PreviewView,
        tuned: Boolean,
    ): Bound {
        val previewUseCase = Preview.Builder().apply {
            if (tuned) setResolutionSelector(aspectSelector())
        }.build()
        val captureUseCase = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .apply {
                if (tuned) {
                    setJpegQuality(92)
                    setResolutionSelector(aspectSelector())
                }
            }
            .build()
        val rotation = displayRotation(view)
        previewUseCase.targetRotation = rotation
        captureUseCase.targetRotation = rotation
        previewUseCase.setSurfaceProvider(view.surfaceProvider)
        cameraProvider.unbindAll()
        val opened = if (!tuned) {
            cameraProvider.bindToLifecycle(owner, selector, previewUseCase, captureUseCase)
        } else {
            val viewPort = view.getViewPort(rotation)
            if (viewPort == null) {
                cameraProvider.bindToLifecycle(owner, selector, previewUseCase, captureUseCase)
            } else {
                val group = UseCaseGroup.Builder()
                    .setViewPort(viewPort)
                    .addUseCase(previewUseCase)
                    .addUseCase(captureUseCase)
                    .build()
                cameraProvider.bindToLifecycle(owner, selector, group)
            }
        }
        return Bound(previewUseCase, captureUseCase, opened)
    }

    private fun installTouch(view: PreviewView) {
        val scaleDetector = ScaleGestureDetector(
            view.context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val state = camera?.cameraInfo?.zoomState?.value ?: return false
                    val next = (state.zoomRatio * detector.scaleFactor)
                        .coerceIn(state.minZoomRatio, state.maxZoomRatio)
                    camera?.cameraControl?.setZoomRatio(next)
                    return true
                }
            },
        )
        view.setOnTouchListener { _, event ->
            val scaling = scaleDetector.isInProgress
            scaleDetector.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP && !scaling) {
                focus(view, event.x, event.y)
            }
            true
        }
    }

    private fun focus(view: PreviewView, x: Float, y: Float) {
        val control = camera?.cameraControl ?: return
        try {
            val point = view.meteringPointFactory.createPoint(x, y)
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
            control.startFocusAndMetering(action)
            onFocusPoint?.invoke(x, y)
        } catch (_: Exception) {
            // Letterboxed areas and a few camera HALs reject the point.
        }
    }

    private fun watchZoom(owner: LifecycleOwner, opened: Camera) {
        zoomObserver?.let { previous -> opened.cameraInfo.zoomState.removeObserver(previous) }
        val observer = Observer<ZoomState> { state ->
            onZoomChanged?.invoke(state.minZoomRatio, state.maxZoomRatio, state.zoomRatio)
        }
        zoomObserver = observer
        opened.cameraInfo.zoomState.observe(owner, observer)
    }

    private fun chooseSelector(cameraProvider: ProcessCameraProvider): CameraSelector? {
        val back = CameraSelector.DEFAULT_BACK_CAMERA
        val front = CameraSelector.DEFAULT_FRONT_CAMERA
        return when {
            hasCamera(cameraProvider, back) -> back
            hasCamera(cameraProvider, front) -> front
            else -> null
        }
    }

    private fun hasCamera(cameraProvider: ProcessCameraProvider, selector: CameraSelector): Boolean {
        return try {
            cameraProvider.hasCamera(selector)
        } catch (_: Exception) {
            false
        }
    }

    private fun isFront(selector: CameraSelector): Boolean {
        return try {
            selector.lensFacing == CameraSelector.LENS_FACING_FRONT
        } catch (_: Exception) {
            false
        }
    }

    private fun aspectSelector(): ResolutionSelector {
        return ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
    }

    private suspend fun awaitLayout(view: PreviewView) {
        if (view.isAttachedToWindow && view.width > 0 && view.height > 0) return
        suspendCancellableCoroutine { continuation ->
            val listener = object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    changed: View,
                    left: Int,
                    top: Int,
                    right: Int,
                    bottom: Int,
                    oldLeft: Int,
                    oldTop: Int,
                    oldRight: Int,
                    oldBottom: Int,
                ) {
                    if (changed.width > 0 && changed.height > 0 && continuation.isActive) {
                        changed.removeOnLayoutChangeListener(this)
                        continuation.resume(Unit)
                    }
                }
            }
            view.addOnLayoutChangeListener(listener)
            continuation.invokeOnCancellation { view.removeOnLayoutChangeListener(listener) }
            view.post {
                if (view.width > 0 && view.height > 0 && continuation.isActive) {
                    view.removeOnLayoutChangeListener(listener)
                    continuation.resume(Unit)
                }
            }
        }
    }

    private fun displayRotation(view: View): Int {
        return view.display?.rotation ?: Surface.ROTATION_0
    }

    private data class Bound(
        val preview: Preview,
        val capture: ImageCapture,
        val camera: Camera,
    )

    private companion object {
        const val TAG = "DocumentCamera"
    }
}
