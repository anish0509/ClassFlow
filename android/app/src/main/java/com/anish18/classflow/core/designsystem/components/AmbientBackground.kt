package com.anish18.classflow.core.designsystem.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.anish18.classflow.core.designsystem.theme.ThemeState
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_WALLPAPER_DIM = 2048

private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var inSampleSize = 1
    if (height > maxDim || width > maxDim) {
        val halfH = height / 2
        val halfW = width / 2
        while ((halfH / inSampleSize) >= maxDim && (halfW / inSampleSize) >= maxDim) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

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
                val parsedColor = remember(colorHex, isDark) {
                    try {
                        Color(colorHex.toColorInt())
                    } catch (_: Exception) {
                        if (isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
                    }
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = parsedColor)
                    if (isDark && dimLevel > 0f) {
                        drawRect(color = Color.Black.copy(alpha = dimLevel * 0.4f))
                    }
                }
            }

            "gradient" -> {
                val gradientColors = remember(gradientId) {
                    when (gradientId) {
                        "cyberpunk" -> listOf(Color(0xFF0F0C20), Color(0xFF2B1055), Color(0xFF591A73))
                        "sunset" -> listOf(Color(0xFF2D0B1E), Color(0xFF6B1D38), Color(0xFFA83248), Color(0xFFD97736))
                        "deep_space" -> listOf(Color(0xFF05050A), Color(0xFF0F172A), Color(0xFF1E1B4B))
                        "ocean" -> listOf(Color(0xFF021B2B), Color(0xFF004E64), Color(0xFF25A18E))
                        "emerald" -> listOf(Color(0xFF062016), Color(0xFF0B4F37), Color(0xFF137547))
                        "neon_velvet" -> listOf(Color(0xFF160826), Color(0xFF38104E), Color(0xFF822FAF))
                        "solar_flare" -> listOf(Color(0xFF1A0A00), Color(0xFF4A1A05), Color(0xFF9E4712))
                        else -> listOf(Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF3A506B), Color(0xFF5BC0BE))
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val brush = Brush.linearGradient(
                                colors = gradientColors,
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                            val overlay = if (isDark) Color.Black.copy(alpha = dimLevel * 0.45f) else Color.White.copy(alpha = 0.15f)
                            onDrawBehind {
                                drawRect(brush = brush)
                                drawRect(color = overlay)
                            }
                        }
                )
            }

            "custom_image" -> {
                val context = LocalContext.current
                var imageBitmap by remember(imageUri) { mutableStateOf<ImageBitmap?>(null) }

                LaunchedEffect(imageUri, context) {
                    if (imageUri.isNullOrEmpty()) {
                        imageBitmap = null
                        return@LaunchedEffect
                    }
                    val decoded = withContext(Dispatchers.IO) {
                        try {
                            val bitmap: Bitmap? = if (imageUri.startsWith("/") || imageUri.startsWith("file:")) {
                                val cleanPath = imageUri.toUri().path ?: imageUri.removePrefix("file://").removePrefix("file:")
                                val file = File(cleanPath)
                                if (file.exists()) {
                                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                                    val opts = BitmapFactory.Options().apply {
                                        inSampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_WALLPAPER_DIM)
                                        inPreferredConfig = Bitmap.Config.ARGB_8888
                                        inMutable = false
                                    }
                                    BitmapFactory.decodeFile(file.absolutePath, opts)
                                } else null
                            } else {
                                val uri = imageUri.toUri()
                                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                                }
                                val opts = BitmapFactory.Options().apply {
                                    inSampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_WALLPAPER_DIM)
                                    inPreferredConfig = Bitmap.Config.ARGB_8888
                                    inMutable = false
                                }
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    BitmapFactory.decodeStream(stream, null, opts)
                                }
                            }
                            bitmap?.asImageBitmap()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w("BackgroundMesh", "Failed to decode custom wallpaper", e)
                            null
                        }
                    }
                    imageBitmap = decoded
                }

                val currentBitmap = imageBitmap
                if (currentBitmap != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val imageWidth = currentBitmap.width.toFloat()
                        val imageHeight = currentBitmap.height.toFloat()
                        if (imageWidth <= 0f || imageHeight <= 0f) return@Canvas
                        val canvasWidth = size.width
                        val canvasHeight = size.height

                        val scale = maxOf(canvasWidth / imageWidth, canvasHeight / imageHeight)
                        val scaledWidth = imageWidth * scale
                        val scaledHeight = imageHeight * scale
                        val left = (canvasWidth - scaledWidth) / 2f
                        val top = (canvasHeight - scaledHeight) / 2f

                        drawImage(
                            image = currentBitmap,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(scaledWidth.toInt().coerceAtLeast(1), scaledHeight.toInt().coerceAtLeast(1))
                        )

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
 * Pure AMOLED Black in Dark Mode, iOS Grouped Background in Light Mode.
 * - Dark Mode: Pure OLED True Black (#000000) for battery savings and high contrast.
 * - Light Mode: Apple grouped background (#F2F2F7) for card separation.
 */
@Composable
private fun DefaultMesh(isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(color = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7))
    }
}

