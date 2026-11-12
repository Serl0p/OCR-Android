package ph.gov.philrice.ocrreader.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream

internal class UnreadableImageException(
    val reason: Reason,
) : Exception() {
    enum class Reason { Format, TooLarge, Failed }
}

internal object BitmapLoader {
    private const val MAX_DIMENSION = 2048

    fun load(context: Context, uri: Uri): Bitmap = decodeUri(context, uri, MAX_DIMENSION)

    fun loadFile(file: File): Bitmap? {
        if (!file.isFile) return null
        return try {
            decodeFile(file, MAX_DIMENSION)
        } catch (_: UnreadableImageException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun decodeUri(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        return try {
            decode(
                maxDimension = maxDimension,
                open = { openUri(context, uri) },
                orientation = { readOrientation(context, uri) },
            )
        } catch (_: OutOfMemoryError) {
            if (maxDimension <= 1024) throw UnreadableImageException(UnreadableImageException.Reason.TooLarge)
            decodeUri(context, uri, 1024)
        }
    }

    private fun decodeFile(file: File, maxDimension: Int): Bitmap {
        return try {
            decode(
                maxDimension = maxDimension,
                open = { file.inputStream() },
                orientation = { readFileOrientation(file) },
            )
        } catch (_: OutOfMemoryError) {
            if (maxDimension <= 1024) throw UnreadableImageException(UnreadableImageException.Reason.TooLarge)
            decodeFile(file, 1024)
        }
    }

    private fun decode(
        maxDimension: Int,
        open: () -> InputStream?,
        orientation: () -> Int,
    ): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = open() ?: throw UnreadableImageException(UnreadableImageException.Reason.Failed)
        // Bounds-only decode returns a null bitmap even when the size was read.
        boundsStream.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw UnreadableImageException(UnreadableImageException.Reason.Format)
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val decoded = open()?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
            ?: throw UnreadableImageException(UnreadableImageException.Reason.Format)
        return applyOrientation(decoded, orientation())
    }

    private fun openUri(context: Context, uri: Uri): InputStream? {
        return try {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).inputStream() }
            } else {
                context.contentResolver.openInputStream(uri)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readOrientation(context: Context, uri: Uri): Int {
        return try {
            openUri(context, uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun readFileOrientation(file: File): Int {
        return try {
            ExifInterface(file).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = matrixFor(orientation) ?: return ensureSoftware(bitmap)
        return try {
            val transformed = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                matrix,
                true,
            )
            if (transformed != bitmap) bitmap.recycle()
            ensureSoftware(transformed)
        } catch (oom: OutOfMemoryError) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw oom
        }
    }

    private fun ensureSoftware(bitmap: Bitmap): Bitmap {
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        val copy = try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (oom: OutOfMemoryError) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw oom
        }
        if (copy == null || copy == bitmap) return bitmap
        bitmap.recycle()
        return copy
    }

    private fun matrixFor(orientation: Int): Matrix? {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return null
        }
        return matrix
    }
}
