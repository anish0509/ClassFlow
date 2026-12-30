package com.anish18.classflow.core.designsystem.glass.menu.field

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorSpace
import androidx.core.graphics.createBitmap
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Half
import androidx.annotation.RequiresApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassFieldTexture {
    private class Buffer(val bitmap: Bitmap) {
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }

    private val buffers = ArrayList<Buffer>(RingSize)
    private var slot = -1
    private var current: Buffer? = null
    private var field: GlassGaussianField? = null
    private var generation = Long.MIN_VALUE
    private var upload: ByteBuffer? = null
    private var released = false
    private val emptyBitmap = createBitmap(1, 1)
    private val empty = BitmapShader(
        emptyBitmap,
        Shader.TileMode.CLAMP,
        Shader.TileMode.CLAMP,
    )

    fun preallocate() {
        if (released) return
        while (buffers.size < RingSize) buffers.add(createBuffer(PreparedSize, PreparedSize))
        if (upload == null) {
            upload = ByteBuffer.allocateDirect(buffers[0].bitmap.byteCount).order(ByteOrder.nativeOrder())
        }
    }

    private fun createBuffer(width: Int, height: Int): Buffer = Buffer(
        createBitmap(
            width,
            height,
            Bitmap.Config.RGBA_F16,
            false,
            ColorSpace.get(ColorSpace.Named.LINEAR_EXTENDED_SRGB),
        ).apply { isPremultiplied = false },
    )

    // Intentional raw IEEE-754 half-float encoding into RGBA_F16 upload ByteBuffer.
    @SuppressLint("HalfFloat")
    fun update(value: GlassGaussianField?) {
        if (released) return
        field = value
        if (value == null) {
            current = null
            generation = Long.MIN_VALUE
            return
        }
        if (generation == value.generation) return
        generation = value.generation
        slot = (slot + 1) % RingSize
        var buffer = buffers.getOrNull(slot)
        if (buffer == null || buffer.bitmap.width < value.width || buffer.bitmap.height < value.height) {
            buffer = createBuffer((value.width + 63) / 64 * 64, (value.height + 63) / 64 * 64)
            if (slot < buffers.size) buffers[slot] = buffer else buffers.add(buffer)
        }
        current = buffer
        val size = buffer.bitmap.byteCount
        val bytes = upload?.takeIf { it.capacity() >= size }
            ?: ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).also { upload = it }
        bytes.clear()
        val stride = buffer.bitmap.rowBytes
        val source = value.rgba
        for (row in 0 until value.height) {
            bytes.position(row * stride)
            val start = row * value.width * 4
            for (index in start until start + value.width * 4) bytes.putShort(Half.toHalf(source[index]))
        }
        bytes.rewind()
        buffer.bitmap.copyPixelsFromBuffer(bytes)
    }

    fun bindPrepared(shader: RuntimeShader) {
        if (released || buffers.isEmpty()) return
        shader.setInputBuffer("smoothedField", buffers[0].shader)
        shader.setFloatUniform("smoothedFieldEnabled", 1f)
        shader.setFloatUniform("fieldCoordinateScale", 1f, 1f)
        shader.setFloatUniform("fieldCoordinateOffset", 0.5f, 0.5f)
        shader.setFloatUniform("fieldExtent", PreparedSize.toFloat(), PreparedSize.toFloat())
    }

    fun bind(shader: RuntimeShader) {
        if (released) return
        val value = field
        val input = if (value != null) current?.shader else null
        shader.setInputBuffer("smoothedField", input ?: empty)
        shader.setFloatUniform("smoothedFieldEnabled", if (input != null) 1f else 0f)
        val step = value?.step ?: 1f
        shader.setFloatUniform("fieldCoordinateScale", 1f / step, 1f / step)
        shader.setFloatUniform(
            "fieldCoordinateOffset",
            -(value?.originX ?: 0f) / step + 0.5f,
            -(value?.originY ?: 0f) / step + 0.5f,
        )
        shader.setFloatUniform("fieldExtent", (value?.width ?: 1).toFloat(), (value?.height ?: 1).toFloat())
    }

    fun release() {
        if (released) return
        released = true
        for (buffer in buffers) {
            if (!buffer.bitmap.isRecycled) buffer.bitmap.recycle()
        }
        buffers.clear()
        current = null
        field = null
        upload = null
        if (!emptyBitmap.isRecycled) emptyBitmap.recycle()
    }

    private companion object {
        const val RingSize = 4
        const val PreparedSize = 128
    }
}
