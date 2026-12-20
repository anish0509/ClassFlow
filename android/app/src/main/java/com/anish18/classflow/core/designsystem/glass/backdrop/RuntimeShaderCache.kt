package com.anish18.classflow.core.designsystem.glass.backdrop

import org.intellij.lang.annotations.Language

sealed interface RuntimeShaderCache {

    fun obtainRuntimeShader(key: String, @Language("AGSL") string: String): RuntimeShader
}

internal class RuntimeShaderCacheImpl : RuntimeShaderCache {

    private val runtimeShaders = object : LinkedHashMap<String, RuntimeShader>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RuntimeShader>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        runtimeShaders[key]?.let { return it }
        val shader = RuntimeShader(string)
        if (shader.isUsable) {
            runtimeShaders[key] = shader
        }
        return shader
    }

    fun clear() {
        runtimeShaders.clear()
    }

    private companion object {
        const val MAX_CACHE_ENTRIES = 64
    }
}
