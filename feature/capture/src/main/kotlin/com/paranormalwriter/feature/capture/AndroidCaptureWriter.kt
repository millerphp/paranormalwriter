package com.paranormalwriter.feature.capture

import android.graphics.Bitmap
import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasRenderer
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureUnavailable
import com.paranormalwriter.core.domain.CaptureWriter
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalSnapshot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.time.Duration

/**
 * Thin Android adapter implementing [CaptureWriter] (ADR 008, F-004): on Drawing
 * completion it does a full deterministic redraw via the injected [renderer] into a
 * reused [FrameBuffer], encodes the buffer to a lossless PNG under [baseDir]
 * (`Bitmap.compress`), and assembles the [com.paranormalwriter.core.domain.Capture]
 * via the pure [CaptureAssembly]. A failed write returns `Absent(reason)` without
 * throwing and never leaves a partial file (it is deleted on failure); an Absent
 * does not stop the Session (F-004). EXCLUDED from the JaCoCo gate (Bitmap + file
 * IO bypass the agent); the locator/metadata logic is gated in [CaptureLocator] and
 * [CaptureAssembly].
 */
class AndroidCaptureWriter(
    private val baseDir: File,
    private val renderer: CanvasRenderer,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val quality: Int = PNG_QUALITY,
) : CaptureWriter {

    /** Reused across renders — the render hot path is allocation-free (ADR 005). */
    private val frame = FrameBuffer(renderer.canvasSize)

    override suspend fun write(
        sessionId: SessionId,
        drawingIndex: Int,
        drawing: Drawing,
        startOffset: Duration,
        endOffset: Duration,
        readings: SignalSnapshot,
        activity: ActivityLevel,
    ): CaptureResult = withContext(ioDispatcher) {
        val relative = CaptureLocator.relativePath(sessionId, drawingIndex, endOffset)
        val file = File(baseDir, relative)
        try {
            renderer.render(drawing, frame)
            file.parentFile?.mkdirs()
            val bitmap = FrameBufferImages.toBitmap(frame)
            val encoded = try {
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, quality, out)
                }
            } finally {
                bitmap.recycle()
            }
            if (!encoded) {
                file.delete()
                return@withContext CaptureResult.Absent(CaptureUnavailable.ENCODER_ERROR)
            }
            CaptureResult.Saved(
                CaptureAssembly.assemble(
                    sessionId = sessionId,
                    drawingIndex = drawingIndex,
                    drawing = drawing,
                    startOffset = startOffset,
                    endOffset = endOffset,
                    location = file.absolutePath,
                    size = renderer.canvasSize,
                    readings = readings,
                    activity = activity,
                ),
            )
        } catch (e: IOException) {
            file.delete()
            CaptureResult.Absent(CaptureUnavailable.STORAGE_UNAVAILABLE)
        }
    }

    companion object {
        /** PNG is lossless so `quality` is ignored by the encoder, but pinned. */
        const val PNG_QUALITY: Int = 100
    }
}
