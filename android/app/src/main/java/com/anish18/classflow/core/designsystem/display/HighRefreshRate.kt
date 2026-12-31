package com.anish18.classflow.core.designsystem.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import android.view.View
import android.view.Window
import androidx.core.content.getSystemService

/**
 * Configures [window] to negotiate the highest available display refresh rate
 * (up to 144Hz / 120Hz) matching the active physical resolution, while stepping
 * back to system defaults when Battery Saver is active.
 */
object HighRefreshRate {

    fun apply(context: Context, window: Window) {
        val powerManager = context.getSystemService<PowerManager>()
        val savePower = powerManager?.isPowerSaveMode == true

        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.context.display ?: context.getSystemService<DisplayManager>()?.getDisplay(Display.DEFAULT_DISPLAY)
        } else {
            @Suppress("DEPRECATION")
            window.windowManager.defaultDisplay
        }

        val targetMode: Display.Mode? = if (!savePower && display != null) {
            val active = display.mode
            display.supportedModes
                .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
                .maxByOrNull { it.refreshRate }
        } else {
            null
        }

        val attrs = window.attributes
        val targetModeId = targetMode?.modeId ?: 0
        val targetRate = targetMode?.refreshRate ?: 0f
        if (attrs.preferredDisplayModeId != targetModeId || attrs.preferredRefreshRate != targetRate) {
            attrs.preferredDisplayModeId = targetModeId
            attrs.preferredRefreshRate = targetRate
            window.attributes = attrs
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val desiredCategory = if (savePower) {
                View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
            } else {
                View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }
            window.decorView.requestedFrameRate = desiredCategory
        }
    }
}
