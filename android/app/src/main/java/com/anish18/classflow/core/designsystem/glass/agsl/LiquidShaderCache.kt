package com.anish18.classflow.core.designsystem.glass.agsl

import android.os.Build
import androidx.annotation.RequiresApi
import org.intellij.lang.annotations.Language

/** Cache for reusing compiled [LiquidShader] instances within a single glass draw pass. */
sealed interface LiquidShaderCache {

    /**
     * Returns a cached shader for [key], compiling [string] on first use.
     *
     * @param key Stable identifier for the shader variant (e.g. `"Refraction"`).
     * @param string AGSL source code.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainAGSLShader(key: String, @Language("AGSL") string: String): LiquidShader
}

internal class LiquidShaderCacheImpl : LiquidShaderCache {
    private val agslShaders = object : LinkedHashMap<String, LiquidShader>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LiquidShader>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun obtainAGSLShader(key: String, string: String): LiquidShader {
        agslShaders[key]?.let { return it }
        val shader = LiquidShader(string)
        if (shader.isUsable) {
            agslShaders[key] = shader
        }
        return shader
    }

    fun clear() { agslShaders.clear() }

    private companion object {
        const val MAX_CACHE_ENTRIES = 64
    }
}
