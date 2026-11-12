package ph.gov.philrice.ocrreader.ocr

import android.content.Context

internal class EnginePreferences(context: Context) {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun read(): OcrEngineId = OcrEngineId.fromStored(preferences.getString(KEY, null))

    fun write(id: OcrEngineId) {
        preferences.edit().putString(KEY, id.storageKey).apply()
    }

    private companion object {
        const val FILE = "ocr_reader"
        const val KEY = "engine_id"
    }
}
