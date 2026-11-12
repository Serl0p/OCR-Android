package ph.gov.philrice.ocrreader.ocr

import android.graphics.Bitmap

internal object DocumentEnhancer {
    fun enhance(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        if (width < 3 || height < 3) return source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = IntArray(pixels.size)
        val histogram = IntArray(256)
        for (index in pixels.indices) {
            val color = pixels[index]
            val red = (color shr 16) and 0xFF
            val green = (color shr 8) and 0xFF
            val blue = color and 0xFF
            val luminance = (red * 77 + green * 150 + blue * 29) shr 8
            gray[index] = luminance
            histogram[luminance]++
        }
        val low = histogramPercentile(histogram, pixels.size, 0.02f)
        val high = histogramPercentile(histogram, pixels.size, 0.98f).coerceAtLeast(low + 1)
        for (index in gray.indices) {
            gray[index] = stretchLuminance(gray[index], low, high)
        }
        clearUnderlineRuns(gray, width, height, minimumUnderlineRun(width))
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (index in gray.indices) {
            val tone = gray[index]
            pixels[index] = (0xFF shl 24) or (tone shl 16) or (tone shl 8) or tone
        }
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}
