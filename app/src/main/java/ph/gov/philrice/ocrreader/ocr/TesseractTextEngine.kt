package ph.gov.philrice.ocrreader.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class TesseractTextEngine(
    context: Context,
    private val unavailableMessage: String,
    private val missingDataMessage: String,
) : OcrTextEngine {
    private val appContext = context.applicationContext
    private val lock = Any()
    private var api: TessBaseAPI? = null
    private var failure: EngineUnavailableException? = null

    override suspend fun readLines(bitmap: Bitmap): List<TextLine> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val tess = ensureApi()
            tess.setImage(bitmap)
            try {
                readIterator(tess, bitmap)
            } finally {
                tess.clear()
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            api?.recycle()
            api = null
        }
    }

    private fun ensureApi(): TessBaseAPI {
        failure?.let { throw it }
        api?.let { return it }
        return try {
            val created = open()
            api = created
            created
        } catch (error: EngineUnavailableException) {
            failure = error
            throw error
        } catch (error: UnsatisfiedLinkError) {
            val wrapped = EngineUnavailableException(unavailableMessage)
            wrapped.initCause(error)
            failure = wrapped
            throw wrapped
        }
    }

    private fun open(): TessBaseAPI {
        val dataRoot = installLanguageData()
        val tess = TessBaseAPI()
        val started = tess.init(dataRoot.absolutePath, "eng")
        if (!started) {
            tess.recycle()
            throw EngineUnavailableException(unavailableMessage)
        }
        tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
        return tess
    }

    private fun installLanguageData(): File {
        val root = appContext.filesDir
        val directory = File(root, "tessdata")
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw EngineUnavailableException(unavailableMessage)
        }
        val target = File(directory, "eng.traineddata")
        if (target.isFile && target.length() > 1024) return root
        val copied = runCatching {
            appContext.assets.open("tessdata/eng.traineddata").use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        if (copied.isFailure || !target.isFile || target.length() < 1024) {
            target.delete()
            throw EngineUnavailableException(missingDataMessage)
        }
        return root
    }

    private fun readIterator(tess: TessBaseAPI, bitmap: Bitmap): List<TextLine> {
        val iterator = tess.resultIterator ?: return fallback(tess, bitmap)
        return try {
            val level = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
            val lines = mutableListOf<TextLine>()
            do {
                val text = iterator.getUTF8Text(level)?.trim().orEmpty()
                val box = iterator.getBoundingBox(level)
                if (text.isNotEmpty() && box != null && box.size >= 4) {
                    lines.add(TextLine(text, box[0], box[1], box[2], box[3]))
                }
            } while (iterator.next(level))
            if (lines.isEmpty()) fallback(tess, bitmap) else lines
        } finally {
            iterator.delete()
        }
    }

    private fun fallback(tess: TessBaseAPI, bitmap: Bitmap): List<TextLine> {
        val text = tess.utF8Text?.trim().orEmpty()
        return if (text.isEmpty()) emptyList() else listOf(TextLine(text, 0, 0, bitmap.width, bitmap.height))
    }
}
