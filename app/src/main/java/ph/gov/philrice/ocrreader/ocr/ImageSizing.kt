package ph.gov.philrice.ocrreader.ocr

internal fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var sample = 1
    while (sample < 256 && (ceilDiv(width, sample) > maxDimension || ceilDiv(height, sample) > maxDimension)) {
        sample *= 2
    }
    return sample
}

private fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor
