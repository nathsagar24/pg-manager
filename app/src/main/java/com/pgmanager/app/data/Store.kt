package com.pgmanager.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Where the screens read and change data. The UI only sees [data] and [update]; a store decides where
 * the data lives: [LocalStore] (one JSON file on the phone — demo/offline) or the Firebase-backed
 * store in the cloud package.
 */
abstract class Store {
    abstract val data: StateFlow<AppData>
    /** False until the first copy of the data has arrived (cloud stores). */
    open val ready: StateFlow<Boolean> = MutableStateFlow(true)
    /** Applies a change. Throws IllegalArgumentException/IllegalStateException if it's not allowed. */
    abstract fun update(change: (AppData) -> AppData)
    open fun reset() {}
    open fun close() {}
    open val isCloud: Boolean get() = false
}

class LocalStore(private val file: File) : Store() {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val state = MutableStateFlow(load())
    override val data: StateFlow<AppData> = state

    private fun load(): AppData = try {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else AppData()
    } catch (e: Exception) {
        file.copyTo(File(file.parentFile, file.name + ".corrupt"), overwrite = true)
        AppData()
    }

    @Synchronized
    override fun update(change: (AppData) -> AppData) {
        val next = change(state.value)
        if (next == state.value) return
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), next))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        state.value = next
    }

    override fun reset() = update { AppData() }
}

object Repo {
    @Volatile private var store: LocalStore? = null

    /** The on-device store (demo / offline mode). */
    fun get(context: Context): LocalStore = store ?: synchronized(this) {
        store ?: LocalStore(File(context.applicationContext.filesDir, "pgmanager.json")).also { store = it }
    }
}
