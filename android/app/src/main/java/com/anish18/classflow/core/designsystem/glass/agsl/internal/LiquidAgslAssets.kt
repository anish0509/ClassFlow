package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.content.res.AssetManager
import org.intellij.lang.annotations.Language

/** Loads and caches AGSL shader sources from [ASSET_DIR] in the APK assets. */
internal object GlassAgslAssets {

    private const val ASSET_DIR = "agsl"

    private lateinit var assetManager: AssetManager
    private val cache = mutableMapOf<String, String>()

    fun bind(assetManager: AssetManager) {
        if (!::assetManager.isInitialized) {
            this.assetManager = assetManager
        }
    }

    @Language("AGSL")
    fun load(name: String, vararg includes: String): String {
        val cacheKey = buildString {
            includes.forEach { append(it).append('|') }
            append(name)
        }
        return cache.getOrPut(cacheKey) {
            buildString {
                includes.forEach { include ->
                    append(readRaw(include))
                    append("\n\n")
                }
                append(readRaw(name))
            }
        }
    }

    private fun readRaw(name: String): String {
        check(::assetManager.isInitialized) {
            "Liquid AGSL assets are not initialized. Ensure App Startup runs before drawing glass."
        }
        return assetManager.open("$ASSET_DIR/$name").bufferedReader().use { it.readText() }
    }
}
