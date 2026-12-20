package com.anish18.classflow.core.designsystem.glass.engine

import android.os.Build
import androidx.annotation.RequiresApi
import org.intellij.lang.annotations.Language

/**
 * Compiles each distinct AGSL program at most once and hands back the same [RuntimeShader]
 * afterwards. Shader compilation is expensive; setting uniforms is not.
 */
public sealed interface RuntimeShaderCache {

    /**
     * Returns the cached shader for [key], compiling [string] on first use.
     *
     * [key] must uniquely identify the program text — two different programs sharing a key would
     * return the wrong shader.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    public fun obtainRuntimeShader(key: String, @Language("AGSL") string: String): RuntimeShader
}

internal class RuntimeShaderCacheImpl : RuntimeShaderCache {

    private val runtimeShaders = object : LinkedHashMap<String, RuntimeShader>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RuntimeShader>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        runtimeShaders[key]?.let { return it }
        val shader = RuntimeShader(string)
        if (shader.isUsable) {
            runtimeShaders[key] = shader
        }
        return shader
    }

    /**
     * The same, except the program text is only built on a miss.
     *
     * The eager form takes the source as an argument, so a caller that *generates* its program —
     * the merged surface builds a different one per member count — pays for that generation on
     * every call, even when the answer was compiled long ago. In a draw pass that is once per
     * frame, for several kilobytes of text that go straight in the bin.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainRuntimeShader(key: String, source: () -> String): RuntimeShader {
        runtimeShaders[key]?.let { return it }
        val shader = RuntimeShader(source())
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
