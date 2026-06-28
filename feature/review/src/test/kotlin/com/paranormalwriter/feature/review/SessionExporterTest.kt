package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds

/** Pure tests for the deterministic export assembly (F-005 PNG+JSON+summary). 100%. */
class SessionExporterTest {

    private val exporter = SessionExporter(zone = ZoneOffset.UTC)
    private val sessionId = SessionId("s-1")
    private val start = Instant.parse("2026-05-31T12:00:00Z")

    private fun session(ended: Instant? = start.plusSeconds(42), drawingCount: Int = 1) =
        Session(sessionId, start, ended, drawingCount)

    private fun captureLog(vararg captures: com.paranormalwriter.core.domain.Capture) =
        CaptureLog(sessionId, captures.toList())

    private fun strokeLog(vararg strokes: com.paranormalwriter.core.domain.SelectedStroke) =
        StrokeLog(sessionId, strokes.toList())

    @Test
    fun `text summary has header drawings and marks`() {
        val export = exporter.assemble(
            session(drawingCount = 2),
            captureLog(
                capture("c-1", 0, 3.seconds, 8.seconds, "/img/0.png", strokeCount = 4),
                capture("c-2", 1, 20.seconds, 25.seconds, "/img/1.png", strokeCount = 7),
            ),
            strokeLog(),
            marks = listOf(Mark(MarkId("m-1"), 5.seconds, "knock"), Mark(MarkId("m-2"), 7.seconds, null)),
        )

        val expected = buildString {
            append("Paranormal Writer — Session\n")
            append("Started: 2026-05-31 12:00:00\n")
            append("Stopped: 2026-05-31 12:00:42\n")
            append("Duration: 42s\n")
            append("Drawings: 2\n")
            append("\n")
            append("Drawings\n")
            append("00:03.000 — Drawing 0 — 4 strokes\n")
            append("00:20.000 — Drawing 1 — 7 strokes\n")
            append("\n")
            append("Marks\n")
            append("00:05.000 — knock\n")
            append("00:07.000\n")
        }
        assertEquals(expected, export.summaryText)
    }

    @Test
    fun `text summary shows placeholders when empty and in-progress`() {
        val export = exporter.assemble(
            session(ended = null, drawingCount = 0),
            captureLog(),
            strokeLog(),
            marks = emptyList(),
        )
        assertTrue(export.summaryText.contains("Stopped: in progress"))
        assertTrue(export.summaryText.contains("Duration: in progress"))
        assertTrue(export.summaryText.contains("Drawings\n(none)"))
        assertTrue(export.summaryText.contains("Marks\n(none)"))
        assertFalse(export.hasImages)
        assertTrue(export.imageLocations.isEmpty())
    }

    @Test
    fun `empty-string note is omitted from the text entry`() {
        val export = exporter.assemble(
            session(),
            captureLog(),
            strokeLog(),
            marks = listOf(Mark(MarkId("m-1"), 2.seconds, "")),
        )
        assertTrue(export.summaryText.contains("00:02.000\n"))
    }

    @Test
    fun `json bundle embeds captures strokes and marks`() {
        val export = exporter.assemble(
            session(drawingCount = 1),
            captureLog(
                capture(
                    "c-1", 0, 3.seconds, 8.seconds, "/img/0.png",
                    strokeCount = 1,
                    signals = mapOf(SignalId.LIGHT to 0.25),
                    activity = 0.5,
                ),
            ),
            strokeLog(
                selectedStroke(
                    "u-1", 3.seconds, drawingIndex = 0, bankIndex = 42,
                    placement = placement(
                        advance = 0.0, drift = 0.0, size = 0.0, lean = 0.0,
                        width = 0.0, opacity = 0.0, hue = 0.0,
                    ),
                    signals = mapOf(SignalId.LIGHT to 0.25),
                    activity = 0.5,
                ),
            ),
            marks = listOf(Mark(MarkId("m-1"), 5.seconds, "knock")),
        )

        val expected = """{"sessionId":"s-1",""" +
            """"startedAt":"2026-05-31T12:00:00Z",""" +
            """"endedAt":"2026-05-31T12:00:42Z",""" +
            """"drawingCount":1,""" +
            """"captures":[{"drawingIndex":0,"startOffsetMs":3000,"endOffsetMs":8000,""" +
            """"image":"/img/0.png","format":"image/png","width":8,"height":8,"strokeCount":1,""" +
            """"signals":{"LIGHT":0.25},"activityLevel":0.5}],""" +
            """"strokes":[{"strokeId":"u-1","offsetMs":3000,"drawingIndex":0,"bankIndex":42,""" +
            """"placement":{"ADVANCE":0,"DRIFT":0,"SIZE":0,"LEAN":0,"WIDTH":0,"OPACITY":0,"HUE":0},""" +
            """"signals":{"LIGHT":0.25},"activityLevel":0.5}],""" +
            """"marks":[{"offsetMs":5000,"note":"knock"}]}"""
        assertEquals(expected, export.bundleJson)
        assertTrue(export.hasImages)
        assertEquals(listOf("/img/0.png"), export.imageLocations)
    }

    @Test
    fun `json renders fractional readings and null endedAt`() {
        val export = exporter.assemble(
            session(ended = null, drawingCount = 0),
            captureLog(),
            strokeLog(
                selectedStroke(
                    "u-1", 1.seconds, drawingIndex = 0, bankIndex = 1,
                    placement = placement(hue = 0.25),
                    signals = mapOf(SignalId.AUDIO_RMS to 0.125),
                    activity = 0.75,
                ),
            ),
            marks = emptyList(),
        )
        assertTrue(export.bundleJson.contains(""""endedAt":null"""))
        assertTrue(export.bundleJson.contains(""""HUE":0.25"""))
        assertTrue(export.bundleJson.contains(""""AUDIO_RMS":0.125"""))
        assertTrue(export.bundleJson.contains(""""activityLevel":0.75"""))
    }

    @Test
    fun `json escapes special characters in notes`() {
        val export = exporter.assemble(
            session(),
            captureLog(),
            strokeLog(),
            marks = listOf(Mark(MarkId("m-1"), 0.seconds, "a\"b\\c\nl\tt\rr")),
        )
        assertTrue(export.bundleJson.contains("""\"b\\c"""))
        assertTrue(export.bundleJson.contains("""\n"""))
        assertTrue(export.bundleJson.contains("""\t"""))
        assertTrue(export.bundleJson.contains("""\r"""))
    }

    @Test
    fun `multiple json marks are comma separated and null notes preserved`() {
        val export = exporter.assemble(
            session(),
            captureLog(),
            strokeLog(),
            marks = listOf(Mark(MarkId("m-1"), 0.seconds, null), Mark(MarkId("m-2"), 1.seconds, "x")),
        )
        assertTrue(export.bundleJson.contains(""""marks":[{"offsetMs":0,"note":null},{"offsetMs":1000,"note":"x"}]"""))
    }

    @Test
    fun `json comma-separates multiple strokes and multiple signals`() {
        val export = exporter.assemble(
            session(),
            captureLog(),
            strokeLog(
                selectedStroke(
                    "u-1", 1.seconds, drawingIndex = 0, bankIndex = 1,
                    signals = mapOf(SignalId.LIGHT to 0.3, SignalId.AUDIO_RMS to 0.4),
                ),
                selectedStroke("u-2", 2.seconds, drawingIndex = 0, bankIndex = 2),
            ),
            marks = emptyList(),
        )
        // Two strokes → the strokes-array index>0 separator is exercised.
        assertTrue(export.bundleJson.contains(""""strokeId":"u-1""""))
        assertTrue(export.bundleJson.contains(""""strokeId":"u-2""""))
        // Two signals on one stroke → the signals !first separator is exercised.
        assertTrue(export.bundleJson.contains(""""signals":{"LIGHT":0.3,"AUDIO_RMS":0.4}"""))
    }

    @Test
    fun `captures are ordered by start offset in both artifacts`() {
        val export = exporter.assemble(
            session(drawingCount = 2),
            captureLog(
                capture("c-2", 1, 20.seconds, 25.seconds, "/img/1.png"),
                capture("c-1", 0, 2.seconds, 8.seconds, "/img/0.png"),
            ),
            strokeLog(),
            marks = emptyList(),
        )
        assertEquals(listOf("/img/0.png", "/img/1.png"), export.imageLocations)
        assertTrue(export.bundleJson.indexOf("/img/0.png") < export.bundleJson.indexOf("/img/1.png"))
    }

    @Test
    fun `default zone exporter assembles without throwing`() {
        val export = SessionExporter().assemble(session(), captureLog(), strokeLog(), emptyList())
        assertTrue(export.summaryText.isNotEmpty())
    }
}
