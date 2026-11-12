package ph.gov.philrice.ocrreader.ocr

internal enum class SeedField {
    SEED_CLASS,
    VARIETY,
    LABORATORY_NO,
    LOT_NO,
    SEED_GROWER,
    ADDRESS,
    PURE_SEED,
    INERT_MATTER,
    OTHER_VARIETIES,
    WEED_SEED,
    OTHER_CROP_SEED,
    GERMINATION,
    MOISTURE,
    DATE_TEST_COMPLETED,
    DATE_HARVESTED,
    SEED_INSPECTOR,
    WEIGHT,
}

internal data class SeedTag(
    val values: Map<SeedField, String> = emptyMap(),
) {
    fun value(field: SeedField): String = values[field].orEmpty()

    fun with(field: SeedField, value: String): SeedTag = copy(values = values + (field to value))

    val filledCount: Int get() = values.values.count { it.isNotBlank() }
}

private data class LabelSpec(val field: SeedField, val pattern: Regex)

private val percent = """(?:\s*\(\s*%\s*\)|\s*%)?"""

private val labels = listOf(
    LabelSpec(SeedField.SEED_CLASS, Regex("""\bseed\s+class\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.LABORATORY_NO, Regex("""\b(?:laboratory|lab)\.?\s+no\.?\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.LOT_NO, Regex("""\blot\s+no\.?\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.SEED_GROWER, Regex("""\bseed\s+grower\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.PURE_SEED, Regex("""\bpure\s+seed\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.INERT_MATTER, Regex("""\binert\s+matter\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.WEED_SEED, Regex("""\bweed\s+seed\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.OTHER_CROP_SEED, Regex("""\bother\s+crop\s+seed\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(
        SeedField.OTHER_VARIETIES,
        Regex("""\bgrains\s+per\s+500\s*g(?:\s*\(\s*no\.?\s*\))?""", RegexOption.IGNORE_CASE),
    ),
    LabelSpec(SeedField.OTHER_VARIETIES, Regex("""\bother\s+varieties\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.GERMINATION, Regex("""\bgermination\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.MOISTURE, Regex("""\bmoisture\s+content\b$percent""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.DATE_TEST_COMPLETED, Regex("""\bdate\s+test\s+completed\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.DATE_HARVESTED, Regex("""\bdate\s+harvested\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.SEED_INSPECTOR, Regex("""\bseed\s+inspector\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.ADDRESS, Regex("""\baddress\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.VARIETY, Regex("""\bvariety\b""", RegexOption.IGNORE_CASE)),
    LabelSpec(SeedField.WEIGHT, Regex("""\b(?:net\s+)?weight\b""", RegexOption.IGNORE_CASE)),
)

private val weightPattern = Regex("""\b\d+(?:\.\d+)?\s*kg\b""", RegexOption.IGNORE_CASE)

private data class Hit(val field: SeedField, val range: IntRange)

internal fun parseSeedTag(text: String): SeedTag {
    val flat = text.replace(Regex("""\s+"""), " ").trim()
    if (flat.isEmpty()) return SeedTag()
    val hits = labels.flatMap { spec ->
        spec.pattern.findAll(flat).map { Hit(spec.field, it.range) }
    }
    val kept = mutableListOf<Hit>()
    val ordered = hits.sortedWith(compareBy({ it.range.first }, { -(it.range.last - it.range.first) }))
    for (hit in ordered) {
        if (kept.none { rangesOverlap(it.range, hit.range) }) kept += hit
    }
    val placed = kept.sortedBy { it.range.first }
    val values = mutableMapOf<SeedField, String>()
    for (index in placed.indices) {
        val start = placed[index].range.last + 1
        val end = if (index + 1 < placed.size) placed[index + 1].range.first else flat.length
        val value = cleanValue(flat.substring(start, end.coerceAtLeast(start)))
        if (value.isNotEmpty() && values[placed[index].field].isNullOrBlank()) {
            values[placed[index].field] = value
        }
    }
    val weight = weightPattern.find(flat)?.value?.replace(Regex("""\s+"""), " ")?.trim()
    if (!weight.isNullOrEmpty()) values[SeedField.WEIGHT] = weight
    return SeedTag(values)
}

internal fun SeedTag.toStoredText(): String {
    return SeedField.entries.mapNotNull { field ->
        val value = value(field)
        if (value.isBlank()) null else "${field.storedLabel()}: $value"
    }.joinToString("\n")
}

internal fun SeedField.storedLabel(): String {
    return when (this) {
        SeedField.SEED_CLASS -> "Seed class"
        SeedField.VARIETY -> "Variety"
        SeedField.LABORATORY_NO -> "Laboratory no."
        SeedField.LOT_NO -> "Lot no."
        SeedField.SEED_GROWER -> "Seed grower"
        SeedField.ADDRESS -> "Address"
        SeedField.PURE_SEED -> "Pure seed (%)"
        SeedField.INERT_MATTER -> "Inert matter (%)"
        SeedField.OTHER_VARIETIES -> "Other varieties"
        SeedField.WEED_SEED -> "Weed seed (%)"
        SeedField.OTHER_CROP_SEED -> "Other crop seed (%)"
        SeedField.GERMINATION -> "Germination (%)"
        SeedField.MOISTURE -> "Moisture content (%)"
        SeedField.DATE_TEST_COMPLETED -> "Date test completed"
        SeedField.DATE_HARVESTED -> "Date harvested"
        SeedField.SEED_INSPECTOR -> "Seed inspector"
        SeedField.WEIGHT -> "Net weight"
    }
}

private fun cleanValue(raw: String): String {
    return raw
        .replace(weightPattern, " ")
        .replace(Regex("""\s+"""), " ")
        .trim { it.isWhitespace() || it in ":-–|.,;" }
}

private fun rangesOverlap(first: IntRange, second: IntRange): Boolean {
    return first.first <= second.last && second.first <= first.last
}
