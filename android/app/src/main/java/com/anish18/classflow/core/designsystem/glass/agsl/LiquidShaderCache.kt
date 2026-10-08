package com.anish18.classflow.core.designsystem.glass.agsl

import org.intellij.lang.annotations.Language

/** Cache for reusing compiled [LiquidShader] instances within a single glass draw pass. */
sealed interface LiquidShaderCache {

    /**
     * Returns a cached shader for [key], compiling [string] on first use.
     *
     * @param key Stable identifier for the shader variant (e.g. `"Refraction"`).
     * @param string AGSL source code.
     */
    fun obtainAGSLShader(key: String, @Language("AGSL") string: String): LiquidShader
}

internal class LiquidShaderCacheImpl : LiquidShaderCache {
    private val agslShaders = mutableMapOf<String, LiquidShader>()

    override fun obtainAGSLShader(key: String, string: String): LiquidShader {
        return agslShaders.getOrPut(key) { LiquidShader(string) }
    }

    fun clear() { agslShaders.clear() }
}
