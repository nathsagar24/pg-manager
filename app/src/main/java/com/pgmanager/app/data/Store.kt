package com.pgmanager.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Local, on-device store. Everything lives in one JSON file; documents and signatures are image files
 * next to it. Kept behind this small class so a cloud backend can replace it later.
 */
class Store(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state

    private fun load(): AppData = try {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else AppData()
    } catch (e: Exception) {
        file.copyTo(File(file.parentFile, file.name + ".corrupt"), overwrite = true)
        AppData()
    }

    @Synchronized
    fun update(change: (AppData) -> AppData) {
        val next = change(state.value)
        if (next == state.value) return
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), next))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        state.value = next
    }

    fun reset() = update { AppData() }
}

object Repo {
    @Volatile private var store: Store? = null

    fun get(context: Context): Store = store ?: synchronized(this) {
        store ?: Store(File(context.applicationContext.filesDir, "pgmanager.json")).also { store = it }
    }
}
