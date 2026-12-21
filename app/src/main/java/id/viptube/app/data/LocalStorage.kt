package id.viptube.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LocalStorage(context: Context) {
    private val prefs = context.getSharedPreferences("viptube_local_store", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): LocalDataState {
        val raw = prefs.getString(KEY_DATA, null) ?: return LocalDataState()
        return try {
            json.decodeFromString<LocalDataState>(raw)
        } catch (_: Exception) {
            LocalDataState()
        }
    }

    fun save(state: LocalDataState) {
        prefs.edit().putString(KEY_DATA, json.encodeToString(state)).apply()
    }

    companion object {
        private const val KEY_DATA = "state_v1"
    }
}
