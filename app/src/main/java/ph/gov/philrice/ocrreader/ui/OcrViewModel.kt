package ph.gov.philrice.ocrreader.ui

import android.app.Application
import android.util.Log
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.gov.philrice.ocrreader.R
import ph.gov.philrice.ocrreader.data.ScanRecord
import ph.gov.philrice.ocrreader.data.ScanRepository
import ph.gov.philrice.ocrreader.ocr.BitmapLoader
import ph.gov.philrice.ocrreader.ocr.EngineUnavailableException
import ph.gov.philrice.ocrreader.ocr.OcrEngineId
import ph.gov.philrice.ocrreader.ocr.RecognitionPipeline
import ph.gov.philrice.ocrreader.ocr.SeedField
import ph.gov.philrice.ocrreader.ocr.SeedTag
import ph.gov.philrice.ocrreader.ocr.UnreadableImageException
import ph.gov.philrice.ocrreader.ocr.parseSeedTag
import ph.gov.philrice.ocrreader.ocr.toStoredText

internal class OcrViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val repository = ScanRepository(application)
    private val pipeline = RecognitionPipeline(application)
    private val edits = Channel<Pair<String, String>>(capacity = Channel.CONFLATED)
    private val _ui = MutableStateFlow(
        OcrUiState(
            engine = pipeline.selected(),
            engineDetail = pipeline.detail(pipeline.selected()),
        ),
    )
    private var recognizeJob: Job? = null

    val uiState: StateFlow<OcrUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for ((id, value) in edits) {
                repository.updateText(id, value)
            }
        }
        viewModelScope.launch { restore() }
    }

    fun showCamera() {
        _ui.update { it.copy(screen = AppScreen.Camera, error = null) }
    }

    fun selectEngine(id: OcrEngineId) {
        pipeline.select(id)
        _ui.update { it.copy(engine = id, engineDetail = pipeline.detail(id)) }
    }

    fun goHome() {
        savedStateHandle.remove<String>(KEY_CURRENT)
        _ui.update {
            it.copy(
                screen = AppScreen.Home,
                current = null,
                preview = null,
                busy = false,
                error = null,
                seedTag = SeedTag(),
            )
        }
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) { repository.list() }
            _ui.update { state ->
                if (state.screen == AppScreen.Home) state.copy(history = history) else state
            }
        }
    }

    fun cancelReading() {
        recognizeJob?.cancel()
        goHome()
    }

    fun openScan(id: String) {
        viewModelScope.launch {
            val record = withContext(Dispatchers.IO) { repository.find(id) } ?: return@launch
            val image = withContext(Dispatchers.IO) { loadPreview(id) }
            savedStateHandle[KEY_CURRENT] = id
            val presented = present(record.text)
            _ui.update {
                it.copy(
                    screen = presented.screen,
                    current = record.copy(text = presented.text),
                    preview = image,
                    busy = false,
                    error = null,
                    seedTag = presented.tag,
                )
            }
        }
    }

    fun recognize(uri: Uri, deleteSourceAfter: Boolean) {
        recognizeJob?.cancel()
        recognizeJob = viewModelScope.launch {
            _ui.update {
                it.copy(
                    screen = AppScreen.Result,
                    busy = true,
                    error = null,
                    current = null,
                    preview = null,
                    seedTag = SeedTag(),
                )
            }
            var decoded: Bitmap? = null
            try {
                decoded = withContext(Dispatchers.IO) { BitmapLoader.load(getApplication(), uri) }
                _ui.update { it.copy(preview = decoded) }
                val engine = pipeline.selected()
                val text = pipeline.recognize(decoded, engine)
                if (!isActive) return@launch
                val presented = present(text)
                val saved = try {
                    withContext(Dispatchers.IO) { repository.save(presented.text, decoded) }
                } catch (_: Exception) {
                    null
                }
                if (!isActive) return@launch
                if (saved == null) {
                    _ui.update {
                        it.copy(
                            screen = presented.screen,
                            busy = false,
                            preview = decoded,
                            seedTag = presented.tag,
                            current = ScanRecord(
                                id = UNSAVED_ID,
                                createdAtEpochMillis = System.currentTimeMillis(),
                                text = presented.text,
                                persisted = false,
                            ),
                            error = getApplication<Application>().getString(R.string.error_save),
                        )
                    }
                } else {
                    savedStateHandle[KEY_CURRENT] = saved.id
                    val history = withContext(Dispatchers.IO) { repository.list() }
                    _ui.update {
                        it.copy(
                            screen = presented.screen,
                            busy = false,
                            error = null,
                            current = saved,
                            preview = decoded,
                            history = history,
                            seedTag = presented.tag,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "Recognition failed", error)
                _ui.update {
                    it.copy(
                        busy = false,
                        error = messageFor(error),
                        preview = decoded ?: it.preview,
                    )
                }
            } finally {
                if (deleteSourceAfter) {
                    withContext(NonCancellable + Dispatchers.IO) { deleteCapture(uri) }
                }
            }
        }
    }

    fun updateText(value: String) {
        val current = _ui.value.current ?: return
        val updated = current.copy(text = value)
        _ui.update { state ->
            state.copy(
                current = updated,
                history = if (updated.persisted) {
                    state.history.map { item -> if (item.id == updated.id) updated else item }
                } else {
                    state.history
                },
            )
        }
        if (updated.persisted) edits.trySend(updated.id to value)
    }

    fun updateSeedField(field: SeedField, value: String) {
        val current = _ui.value.current ?: return
        val tag = _ui.value.seedTag.with(field, value)
        val text = tag.toStoredText()
        val updated = current.copy(text = text)
        _ui.update { state ->
            state.copy(
                seedTag = tag,
                current = updated,
                history = if (updated.persisted) {
                    state.history.map { item -> if (item.id == updated.id) updated else item }
                } else {
                    state.history
                },
            )
        }
        if (updated.persisted) edits.trySend(updated.id to text)
    }

    fun delete(id: String) {
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) {
                repository.delete(id)
                repository.list()
            }
            val closing = _ui.value.current?.id == id
            if (closing) savedStateHandle.remove<String>(KEY_CURRENT)
            _ui.update { state ->
                state.copy(
                    history = history,
                    current = if (closing) null else state.current,
                    preview = if (closing) null else state.preview,
                    screen = if (closing) AppScreen.Home else state.screen,
                    error = if (closing) null else state.error,
                    seedTag = if (closing) SeedTag() else state.seedTag,
                )
            }
        }
    }

    override fun onCleared() {
        val pending = edits.tryReceive().getOrNull()
        edits.close()
        if (pending != null) repository.updateText(pending.first, pending.second)
        pipeline.close()
        super.onCleared()
    }

    private suspend fun restore() {
        val history = withContext(Dispatchers.IO) { repository.list() }
        val restoredId = savedStateHandle.get<String>(KEY_CURRENT)
        val restored = if (restoredId == null) {
            null
        } else {
            withContext(Dispatchers.IO) { repository.find(restoredId) }
        }
        val image = if (restored == null) null else withContext(Dispatchers.IO) { loadPreview(restored.id) }
        if (restoredId != null && restored == null) {
            savedStateHandle.remove<String>(KEY_CURRENT)
        }
        _ui.update { state ->
            if (state.screen != AppScreen.Home || state.busy) {
                state.copy(history = history)
            } else {
                val opened = restored?.let { scan ->
                    val presented = present(scan.text)
                    scan.copy(text = presented.text) to presented
                }
                state.copy(
                    history = history,
                    current = opened?.first,
                    preview = image,
                    screen = opened?.second?.screen ?: AppScreen.Home,
                    seedTag = opened?.second?.tag ?: SeedTag(),
                )
            }
        }
    }

    private fun loadPreview(id: String): Bitmap? {
        return repository.imageFile(id)?.let { BitmapLoader.loadFile(it) }
    }

    private fun deleteCapture(uri: Uri) {
        if (uri.scheme != "file") return
        val path = uri.path ?: return
        val cache = getApplication<Application>().cacheDir.canonicalFile
        val target = File(path).canonicalFile
        if (target.path.startsWith(cache.path + File.separator)) target.delete()
    }

    private fun present(text: String): PresentedScan {
        val tag = parseSeedTag(text)
        return if (tag.filledCount >= MIN_SEED_FIELDS) {
            PresentedScan(AppScreen.Form, tag, tag.toStoredText())
        } else {
            PresentedScan(AppScreen.Result, SeedTag(), text)
        }
    }

    private fun messageFor(error: Throwable): String {
        val app = getApplication<Application>()
        return when (error) {
            is UnreadableImageException -> when (error.reason) {
                UnreadableImageException.Reason.Format -> app.getString(R.string.error_format)
                UnreadableImageException.Reason.TooLarge -> app.getString(R.string.error_too_large)
                UnreadableImageException.Reason.Failed -> app.getString(R.string.error_read)
            }
            is OutOfMemoryError -> app.getString(R.string.error_too_large)
            is EngineUnavailableException -> error.message ?: app.getString(R.string.error_read)
            else -> app.getString(R.string.error_read)
        }
    }

    private data class PresentedScan(
        val screen: AppScreen,
        val tag: SeedTag,
        val text: String,
    )

    private companion object {
        const val TAG = "OcrReader"
        const val KEY_CURRENT = "current_scan_id"
        const val UNSAVED_ID = "unsaved"
        const val MIN_SEED_FIELDS = 2
    }
}
