package com.paranormalwriter.feature.capture

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.paranormalwriter.core.domain.FrameBuffer

/**
 * Thin Android presentation adapter (ADR 008): turns a pure [FrameBuffer] (ARGB
 * IntArray) into an `ARGB_8888` [Bitmap] / Compose [ImageBitmap] for the live
 * Drawing view. EXCLUDED from the JaCoCo gate — no logic beyond the framework call.
 */
object FrameBufferImages {

    /** Builds an `ARGB_8888` [Bitmap] from the Frame Buffer's pixels. */
    fun toBitmap(frame: FrameBuffer): Bitmap {
        val bmp = Bitmap.createBitmap(
            frame.size.width,
            frame.size.height,
            Bitmap.Config.ARGB_8888,
        )
        bmp.setPixels(frame.pixels, 0, frame.size.width, 0, 0, frame.size.width, frame.size.height)
        return bmp
    }
}

/** Builds a Compose [ImageBitmap] from this Frame Buffer for the live view. */
fun FrameBuffer.toImageBitmap(): ImageBitmap = FrameBufferImages.toBitmap(this).asImageBitmap()
