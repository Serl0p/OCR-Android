package ph.gov.philrice.ocrreader.data

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.json.JSONObject

internal class ScanRepository(context: Context) {
    private val directory = File(context.filesDir, "scans").apply { mkdirs() }
    private val lock = Any()

    fun list(): List<ScanRecord> = synchronized(lock) { listLocked() }

    fun find(id: String): ScanRecord? = synchronized(lock) {
        if (!isSafeId(id)) return null
        val file = File(directory, "$id.json")
        if (!file.isFile) return null
        readLocked(file)
    }

    fun imageFile(id: String): File? = synchronized(lock) {
        if (!isSafeId(id)) return null
        File(directory, "$id.jpg").takeIf { it.isFile }
    }

    fun save(text: String, bitmap: Bitmap): ScanRecord = synchronized(lock) {
        directory.mkdirs()
        val record = ScanRecord(
            id = UUID.randomUUID().toString(),
            createdAtEpochMillis = System.currentTimeMillis(),
            text = text,
        )
        writeLocked(record)
        val image = File(directory, "${record.id}.jpg")
        val wroteImage = runCatching {
            FileOutputStream(image).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) {
                    error("Could not compress scan image")
                }
            }
        }.isSuccess
        if (!wroteImage) image.delete()
        pruneLocked()
        record
    }

    fun updateText(id: String, text: String) {
        synchronized(lock) {
            if (!isSafeId(id)) return
            val existing = readLocked(File(directory, "$id.json")) ?: return
            writeLocked(existing.copy(text = text))
        }
    }

    fun delete(id: String) {
        synchronized(lock) { deleteLocked(id) }
    }

    private fun listLocked(): List<ScanRecord> {
        val files = directory.listFiles { file ->
            file.isFile && file.extension.equals("json", ignoreCase = true)
        } ?: return emptyList()
        return files.mapNotNull { readLocked(it) }
            .sortedByDescending { it.createdAtEpochMillis }
    }

    private fun readLocked(file: File): ScanRecord? {
        val id = file.nameWithoutExtension
        if (!isSafeId(id) || !file.isFile) return null
        return try {
            val json = JSONObject(file.readText())
            ScanRecord(
                id = id,
                createdAtEpochMillis = json.optLong("createdAt"),
                text = json.optString("text"),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun writeLocked(record: ScanRecord) {
        val json = JSONObject()
            .put("id", record.id)
            .put("createdAt", record.createdAtEpochMillis)
            .put("text", record.text)
        File(directory, "${record.id}.json").writeText(json.toString())
    }

    private fun deleteLocked(id: String) {
        if (!isSafeId(id)) return
        File(directory, "$id.json").delete()
        File(directory, "$id.jpg").delete()
    }

    private fun pruneLocked() {
        listLocked().drop(MAX_SCANS).forEach { deleteLocked(it.id) }
    }

    private fun isSafeId(id: String): Boolean = id.matches(SAFE_ID)

    private companion object {
        const val MAX_SCANS = 40
        val SAFE_ID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    }
}
