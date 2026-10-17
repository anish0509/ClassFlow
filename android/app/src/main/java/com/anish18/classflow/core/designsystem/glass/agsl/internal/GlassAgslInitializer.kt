package com.anish18.classflow.core.designsystem.glass.agsl.internal

import android.content.Context
import androidx.startup.Initializer
import com.anish18.classflow.core.designsystem.glass.agsl.isAGSLShaderSupported

internal class GlassAgslInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        if (isAGSLShaderSupported()) {
            GlassAgslAssets.bind(context.applicationContext.assets)
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
