package com.anish18.classflow.core.designsystem.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.anish18.classflow.core.designsystem.theme.ThemeState

@Composable
fun BackgroundMesh(
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val wallpaperType = ThemeState.wallpaperType
    val colorHex = ThemeState.wallpaperColorHex
    val gradientId = ThemeState.wallpaperGradientId
    val imageUri = ThemeState.wallpaperImageUri
    val dimLevel = ThemeState.wallpaperDimLevel

    Box(modifier = modifier.fillMaxSize()) {
        when (wallpaperType) {
            "solid" -> {
                val parsedColor = try {
                    Color(android.graphics.Color.parseColor(colorHex))
                } catch (e: Exception) {
                    if (isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = parsedColor)
                    if (isDark && dimLevel > 0f) {
                        drawRect(color = Color.Black.copy(alpha = dimLevel * 0.4f))
                    }
                }
            }

            "gradient" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val brush = when (gradientId) {
                        "cyberpunk" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF0F0C20), Color(0xFF2B1055), Color(0xFF591A73)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "sunset" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF2D0B1E), Color(0xFF6B1D38), Color(0xFFA83248), Color(0xFFD97736)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "deep_space" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF05050A), Color(0xFF0F172A), Color(0xFF1E1B4B)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "ocean" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF021B2B), Color(0xFF004E64), Color(0xFF25A18E)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "emerald" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF062016), Color(0xFF0B4F37), Color(0xFF137547)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "neon_velvet" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF160826), Color(0xFF38104E), Color(0xFF822FAF)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        "solar_flare" -> Brush.linearGradient(
                            colors = listOf(Color(0xFF1A0A00), Color(0xFF4A1A05), Color(0xFF9E4712)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        else -> Brush.linearGradient( // "aurora"
                            colors = listOf(Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF3A506B), Color(0xFF5BC0BE)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    }
                    drawRect(brush = brush)
                    drawRect(color = if (isDark) Color.Black.copy(alpha = dimLevel * 0.45f) else Color.White.copy(alpha = 0.15f))
                }
            }

            "custom_image" -> {
                val context = LocalContext.current
                val bitmap = remember(imageUri) {
                    if (imageUri.isNullOrEmpty()) null else {
                        try {
                            if (imageUri.startsWith("/") || imageUri.startsWith("file:")) {
                                val cleanPath = imageUri.removePrefix("file:")
                                val file = java.io.File(cleanPath)
                                if (file.exists()) {
                                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                                    var inSampleSize = 1
                                    val maxDim = 2048
                                    if (boundsOpts.outHeight > maxDim || boundsOpts.outWidth > maxDim) {
                                        val halfH = boundsOpts.outHeight / 2
                                        val halfW = boundsOpts.outWidth / 2
                                        while ((halfH / inSampleSize) >= maxDim && (halfW / inSampleSize) >= maxDim) {
                                            inSampleSize *= 2
                                        }
                                    }
                                    val opts = BitmapFactory.Options().apply {
                                        this.inSampleSize = inSampleSize
                                        inPreferredConfig = Bitmap.Config.ARGB_8888
                                        inMutable = false
                                    }
                                    BitmapFactory.decodeFile(file.absolutePath, opts)
                                } else null
                            } else {
                                val uri = android.net.Uri.parse(imageUri)
                                val inputStream = context.contentResolver.openInputStream(uri)
                                val b = BitmapFactory.decodeStream(inputStream)
                                inputStream?.close()
                                b
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            null
                        }
                    }
                }

                if (bitmap != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val imageWidth = bitmap.width.toFloat()
                        val imageHeight = bitmap.height.toFloat()
                        val canvasWidth = size.width
                        val canvasHeight = size.height

                        // Center-Crop calculation
                        val scale = maxOf(canvasWidth / imageWidth, canvasHeight / imageHeight)
                        val scaledWidth = imageWidth * scale
                        val scaledHeight = imageHeight * scale
                        val left = (canvasWidth - scaledWidth) / 2f
                        val top = (canvasHeight - scaledHeight) / 2f

                        drawImage(
                            image = bitmap.asImageBitmap(),
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(scaledWidth.toInt(), scaledHeight.toInt())
                        )

                        // Contrast scrim overlay according to dimLevel
                        drawRect(
                            color = if (isDark) Color.Black.copy(alpha = dimLevel) else Color.White.copy(alpha = (1f - dimLevel) * 0.3f)
                        )
                    }
                } else {
                    DefaultMesh(isDark = isDark)
                }
            }

            else -> { // "default"
                DefaultMesh(isDark = isDark)
            }
        }
    }
}

/**
 * Pure AMOLED Black in Dark Mode, Pure White in Light Mode.
 * - Dark Mode: Pure OLED True Black (0xFF000000) with every pixel turned off for maximum battery savings and infinite contrast.
 * - Light Mode: Clean, crisp Pure White (0xFFFFFFFF) for a distraction-free bright interface.
 */
@Composable
private fun DefaultMesh(isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(color = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7))
    }
}

