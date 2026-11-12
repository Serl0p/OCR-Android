package ph.gov.philrice.ocrreader.ocr

internal data class TextLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

private val valueToken = Regex("""\d+(?:[./:-]\d+)*%?""")

internal fun valueTokenCount(text: String): Int = valueToken.findAll(text).count()

internal fun preferRecognition(original: String, enhanced: String): String {
    val originalValues = valueTokenCount(original)
    val enhancedValues = valueTokenCount(enhanced)
    return when {
        enhancedValues > originalValues -> enhanced
        originalValues > enhancedValues -> original
        enhanced.length >= original.length -> enhanced
        else -> original
    }
}

internal fun arrangeLines(lines: List<TextLine>): String {
    val cleaned = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
    if (cleaned.isEmpty()) return ""
    val rows = mutableListOf<MutableList<TextLine>>()
    for (line in cleaned.sortedWith(compareBy({ it.top }, { it.left }))) {
        val row = rows.lastOrNull()
        if (row != null && belongsToRow(row, line)) {
            row.add(line)
        } else {
            rows.add(mutableListOf(line))
        }
    }
    return rows.joinToString("\n") { row ->
        row.sortedBy { it.left }.joinToString("  ") { it.text }
    }
}

internal fun belongsToRow(row: List<TextLine>, line: TextLine): Boolean {
    if (row.isEmpty()) return false
    val top = row.minOf { it.top }
    val bottom = row.maxOf { it.bottom }
    val overlap = minOf(bottom, line.bottom) - maxOf(top, line.top)
    if (overlap <= 0) return false
    val rowHeight = (bottom - top).coerceAtLeast(1)
    val lineHeight = (line.bottom - line.top).coerceAtLeast(1)
    return overlap.toFloat() / minOf(rowHeight, lineHeight) >= 0.45f
}

internal fun isUnderlinePixel(above: Int, pixel: Int, below: Int): Boolean {
    return pixel <= 120 && above >= pixel + 40 && below >= pixel + 40
}

internal fun minimumUnderlineRun(width: Int): Int {
    return maxOf((width * 0.08f).toInt(), 32)
}

internal fun clearUnderlineRuns(gray: IntArray, width: Int, height: Int, minRun: Int) {
    if (width < 2 || height < 3 || gray.size < width * height) return
    for (y in 1 until height - 1) {
        val row = y * width
        var runStart = -1
        for (x in 0..width) {
            val underline = x < width && isUnderlinePixel(
                above = gray[row - width + x],
                pixel = gray[row + x],
                below = gray[row + width + x],
            )
            if (underline) {
                if (runStart < 0) runStart = x
            } else if (runStart >= 0) {
                if (x - runStart >= minRun) {
                    for (index in runStart until x) gray[row + index] = 255
                }
                runStart = -1
            }
        }
    }
}

internal fun histogramPercentile(histogram: IntArray, total: Int, fraction: Float): Int {
    if (total <= 0 || histogram.isEmpty()) return 0
    val target = ((total - 1) * fraction.coerceIn(0f, 1f)).toInt().coerceIn(0, total - 1)
    var seen = 0
    for (value in histogram.indices) {
        seen += histogram[value]
        if (seen > target) return value
    }
    return histogram.lastIndex
}

internal fun stretchLuminance(value: Int, low: Int, high: Int): Int {
    val span = (high - low).coerceAtLeast(1)
    return ((value - low) * 255 / span).coerceIn(0, 255)
}
