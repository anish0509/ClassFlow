package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.content.res.AssetManager
import android.util.Log
import org.intellij.lang.annotations.Language
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** Loads and caches AGSL shader sources from [ASSET_DIR] in the APK assets. */
internal object GlassAgslAssets {

    private const val TAG = "GlassAgslAssets"
    private const val ASSET_DIR = "agsl"

    @Volatile
    private var assetManager: AssetManager? = null
    private val cache = ConcurrentHashMap<String, String>()

    fun bind(assetManager: AssetManager) {
        if (this.assetManager == null) {
            this.assetManager = assetManager
        }
    }

    @Language("AGSL")
    fun load(name: String, vararg includes: String): String {
        val cacheKey = buildString {
            includes.forEach { append(it).append('|') }
            append(name)
        }
        cache[cacheKey]?.let { return it }

        val manager = assetManager
        if (manager == null) {
            Log.w(TAG, "AGSL assets not initialized yet; skipping shader $name")
            return ""
        }

        val combined = buildString {
            for (include in includes) {
                val src = readRaw(manager, include) ?: return ""
                append(src)
                append("\n\n")
            }
            val main = readRaw(manager, name) ?: return ""
            append(main)
        }
        cache.putIfAbsent(cacheKey, combined)
        return combined
    }

    private fun readRaw(manager: AssetManager, name: String): String? {
        return try {
            manager.open("$ASSET_DIR/$name").bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            Log.w(TAG, "Failed to read AGSL asset $name", e)
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unexpected error reading AGSL asset $name", e)
            null
        }
    }
}
