package ph.gov.philrice.ocrreader.data

internal fun scanTitle(text: String, maxLength: Int = 80): String {
    val line = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return ""
    if (line.length <= maxLength) return line
    if (maxLength <= 1) return line.take(maxLength)
    return line.take(maxLength - 1).trimEnd() + "…"
}
