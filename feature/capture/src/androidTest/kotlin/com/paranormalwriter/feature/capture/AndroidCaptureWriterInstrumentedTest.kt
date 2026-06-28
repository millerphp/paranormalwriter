package com.paranormalwriter.feature.capture

import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasRenderer
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureUnavailable
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.StrokeId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/**
 * Instrumented test (ADR 008): a real PNG is written, is decodable as an ARGB
 * bitmap, and the readings round-trip onto the Capture. DO NOT run on a busy
 * device — unit tests + JaCoCo cover the gated logic.
 */
@RunWith(AndroidJUnit4::class)
class AndroidCaptureWriterInstrumentedTest {

    private val canvasSize = CanvasSize(32, 24)

    /** Deterministic fake renderer: paints an opaque magenta canvas. */
    private val renderer = object : CanvasRenderer {
        override val canvasSize: CanvasSize = this@AndroidCaptureWriterInstrumentedTest.canvasSize
        override fun render(drawing: Drawing, out: FrameBuffer): Int {
            out.fill(0xFFFF00FF.toInt())
            return out.pixels.size
        }
    }

    private lateinit var baseDir: File

    @Before
    fun setUp() {
        baseDir = File(
            ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "capture-test-${System.nanoTime()}",
        )
    }

    private fun drawing(): Drawing = Drawing(
        index = 1,
        strokes = listOf(
            SelectedStroke(
                id = StrokeId("s0"),
                offset = 0.milliseconds,
                drawingIndex = 1,
                bankIndex = 5,
                placement = PlacementId.entries.associateWith { 0.5 },
                signals = mapOf(SignalId.LIGHT to 0.4),
                activityLevel = ActivityLevel(0.2),
            ),
        ),
    )

    @Test
    fun writesADecodablePngWithRoundTrippedReadings() = runBlocking {
        val writer = AndroidCaptureWriter(baseDir, renderer)
        val readings = SignalSnapshot(
            capturedAt = Instant.EPOCH,
            signals = mapOf(SignalId.LIGHT to 0.3, SignalId.AUDIO_RMS to 0.7),
        )

        val result = writer.write(
            sessionId = SessionId("sess-1"),
            drawingIndex = 1,
            drawing = drawing(),
            startOffset = 100.milliseconds,
            endOffset = 4_200.milliseconds,
            readings = readings,
            activity = ActivityLevel(0.25),
        )

        assertTrue(result is CaptureResult.Saved)
        val capture = (result as CaptureResult.Saved).capture
        assertEquals("image/png", capture.format)
        assertEquals(canvasSize, capture.size)
        assertEquals(1, capture.strokeCount)
        assertEquals(0.3, capture.signals[SignalId.LIGHT])
        assertEquals(0.7, capture.signals[SignalId.AUDIO_RMS])
        assertEquals(ActivityLevel(0.25), capture.activityLevel)
        assertEquals(100.milliseconds, capture.startOffset)
        assertEquals(4_200.milliseconds, capture.endOffset)

        val file = File(capture.imageLocation)
        assertTrue("png file exists", file.exists())
        val decoded = BitmapFactory.decodeFile(capture.imageLocation)
        assertNotNull("png decodes", decoded)
        assertEquals(canvasSize.width, decoded.width)
        assertEquals(canvasSize.height, decoded.height)
        assertEquals(0xFFFF00FF.toInt(), decoded.getPixel(0, 0))
    }

    @Test
    fun reportsStorageUnavailableWhenBaseDirIsAFile() = runBlocking {
        // Make baseDir a regular file so mkdirs / outputStream fail.
        baseDir.parentFile?.mkdirs()
        baseDir.writeText("not a directory")
        val writer = AndroidCaptureWriter(baseDir, renderer)

        val result = writer.write(
            sessionId = SessionId("sess-2"),
            drawingIndex = 0,
            drawing = drawing(),
            startOffset = 0.milliseconds,
            endOffset = 0.milliseconds,
            readings = SignalSnapshot(Instant.EPOCH, emptyMap()),
            activity = ActivityLevel(0.0),
        )

        assertTrue(result is CaptureResult.Absent)
        assertEquals(
            CaptureUnavailable.STORAGE_UNAVAILABLE,
            (result as CaptureResult.Absent).reason,
        )
    }
}
