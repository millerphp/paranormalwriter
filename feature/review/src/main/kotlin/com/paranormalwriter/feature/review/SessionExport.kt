package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeLog
import java.time.Duration as JavaDuration
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The assembled export artifacts for a Session (F-005 resolved format): a
 * human-readable [summaryText], a machine-readable [bundleJson] of the Stroke Log
 * + Captures + Marks, and the [imageLocations] of the Drawing PNGs (one per
 * Capture). The share adapter turns these into share-sheet streams; this value
 * object carries no Android dependency.
 *
 * @param summaryText the `text/plain` summary (start/stop, duration, drawing count, marks).
 * @param bundleJson the `application/json` Stroke Log + Captures + Marks (re-renderable).
 * @param imageLocations the locators of the saved Drawing PNGs, in gallery order.
 */
data class SessionExport(
    val summaryText: String,
    val bundleJson: String,
    val imageLocations: List<String>,
) {
    /** True when at least one Drawing PNG is part of this export bundle. */
    val hasImages: Boolean get() = imageLocations.isNotEmpty()
}

/**
 * PURE, deterministic assembly of a [SessionExport] from a [Session] + its
 * [CaptureLog] + [StrokeLog] + ordered [Mark]s — F-005. No Android dependency;
 * the wall-clock zone for the header is injected so output is reproducible.
 * Timestamps on the Session time base use [TimeBaseFormat] (`mm:ss.mmm`); all
 * labels/separators/keys are named constants (no magic strings). Gated to 100%.
 *
 * @param zone the zone used to render the Session start/stop times in the header.
 */
class SessionExporter(
    private val zone: ZoneId = ZoneId.systemDefault(),
) {

    private val clockFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern(CLOCK_PATTERN).withZone(zone)

    /**
     * Builds the export artifacts. [captureLog]'s Captures are ordered by
     * [Capture.startOffset]; [strokeLog]'s strokes keep selection order; [marks] are
     * rendered in the order given (the store yields them ordered by offset). When
     * there are no Captures the bundle has no images ([SessionExport.imageLocations]
     * is empty).
     */
    fun assemble(
        session: Session,
        captureLog: CaptureLog,
        strokeLog: StrokeLog,
        marks: List<Mark>,
    ): SessionExport {
        val captures = captureLog.captures.sortedBy { it.startOffset }
        return SessionExport(
            summaryText = buildText(session, captures, marks),
            bundleJson = buildJson(session, captures, strokeLog, marks),
            imageLocations = captures.map { it.imageLocation },
        )
    }

    private fun buildText(session: Session, captures: List<Capture>, marks: List<Mark>): String {
        val sb = StringBuilder()
        sb.append(TITLE_LINE).append(LINE_BREAK)
        sb.append(STARTED_LABEL).append(clockFormatter.format(session.startedAt)).append(LINE_BREAK)
        sb.append(STOPPED_LABEL).append(stoppedText(session)).append(LINE_BREAK)
        sb.append(DURATION_LABEL).append(durationText(session)).append(LINE_BREAK)
        sb.append(DRAWINGS_LABEL).append(session.drawingCount).append(LINE_BREAK)
        sb.append(LINE_BREAK)

        sb.append(DRAWINGS_HEADING).append(LINE_BREAK)
        if (captures.isEmpty()) {
            sb.append(NONE_PLACEHOLDER).append(LINE_BREAK)
        } else {
            for (capture in captures) {
                sb.append(TimeBaseFormat.format(capture.startOffset))
                    .append(ENTRY_SEPARATOR)
                    .append(DRAWING_WORD)
                    .append(capture.drawingIndex)
                    .append(ENTRY_SEPARATOR)
                    .append(capture.strokeCount)
                    .append(STROKES_SUFFIX)
                    .append(LINE_BREAK)
            }
        }
        sb.append(LINE_BREAK)

        sb.append(MARKS_HEADING).append(LINE_BREAK)
        if (marks.isEmpty()) {
            sb.append(NONE_PLACEHOLDER).append(LINE_BREAK)
        } else {
            for (mark in marks) {
                sb.append(TimeBaseFormat.format(mark.offset))
                val note = mark.note
                if (!note.isNullOrEmpty()) {
                    sb.append(ENTRY_SEPARATOR).append(note)
                }
                sb.append(LINE_BREAK)
            }
        }
        return sb.toString()
    }

    private fun buildJson(
        session: Session,
        captures: List<Capture>,
        strokeLog: StrokeLog,
        marks: List<Mark>,
    ): String {
        val sb = StringBuilder()
        sb.append("{")
        sb.append(jsonKey(KEY_SESSION_ID)).append(jsonString(session.id.value)).append(",")
        sb.append(jsonKey(KEY_STARTED_AT)).append(jsonString(session.startedAt.toString())).append(",")
        sb.append(jsonKey(KEY_ENDED_AT))
        val ended = session.endedAt
        if (ended == null) sb.append(JSON_NULL) else sb.append(jsonString(ended.toString()))
        sb.append(",")
        sb.append(jsonKey(KEY_DRAWING_COUNT)).append(session.drawingCount).append(",")

        sb.append(jsonKey(KEY_CAPTURES)).append("[")
        captures.forEachIndexed { index, capture ->
            if (index > 0) sb.append(",")
            appendCapture(sb, capture)
        }
        sb.append("],")

        sb.append(jsonKey(KEY_STROKES)).append("[")
        strokeLog.strokes.forEachIndexed { index, stroke ->
            if (index > 0) sb.append(",")
            appendStroke(sb, stroke)
        }
        sb.append("],")

        sb.append(jsonKey(KEY_MARKS)).append("[")
        marks.forEachIndexed { index, mark ->
            if (index > 0) sb.append(",")
            sb.append("{")
            sb.append(jsonKey(KEY_OFFSET_MS)).append(mark.offset.inWholeMilliseconds).append(",")
            sb.append(jsonKey(KEY_NOTE))
            val note = mark.note
            if (note == null) sb.append(JSON_NULL) else sb.append(jsonString(note))
            sb.append("}")
        }
        sb.append("]")
        sb.append("}")
        return sb.toString()
    }

    private fun appendCapture(sb: StringBuilder, capture: Capture) {
        sb.append("{")
        sb.append(jsonKey(KEY_DRAWING_INDEX)).append(capture.drawingIndex).append(",")
        sb.append(jsonKey(KEY_START_OFFSET_MS)).append(capture.startOffset.inWholeMilliseconds).append(",")
        sb.append(jsonKey(KEY_END_OFFSET_MS)).append(capture.endOffset.inWholeMilliseconds).append(",")
        sb.append(jsonKey(KEY_IMAGE)).append(jsonString(capture.imageLocation)).append(",")
        sb.append(jsonKey(KEY_FORMAT)).append(jsonString(capture.format)).append(",")
        sb.append(jsonKey(KEY_WIDTH)).append(capture.size.width).append(",")
        sb.append(jsonKey(KEY_HEIGHT)).append(capture.size.height).append(",")
        sb.append(jsonKey(KEY_STROKE_COUNT)).append(capture.strokeCount).append(",")
        sb.append(jsonKey(KEY_SIGNALS)).append(signalsJson(capture.signals)).append(",")
        sb.append(jsonKey(KEY_ACTIVITY)).append(numberJson(capture.activityLevel.value))
        sb.append("}")
    }

    private fun appendStroke(sb: StringBuilder, stroke: SelectedStroke) {
        sb.append("{")
        sb.append(jsonKey(KEY_STROKE_ID)).append(jsonString(stroke.id.value)).append(",")
        sb.append(jsonKey(KEY_OFFSET_MS)).append(stroke.offset.inWholeMilliseconds).append(",")
        sb.append(jsonKey(KEY_DRAWING_INDEX)).append(stroke.drawingIndex).append(",")
        sb.append(jsonKey(KEY_BANK_INDEX)).append(stroke.bankIndex).append(",")
        sb.append(jsonKey(KEY_PLACEMENT)).append(placementJson(stroke.placement)).append(",")
        sb.append(jsonKey(KEY_SIGNALS)).append(signalsJson(stroke.signals)).append(",")
        sb.append(jsonKey(KEY_ACTIVITY)).append(numberJson(stroke.activityLevel.value))
        sb.append("}")
    }

    /** Placement as a JSON object keyed by [PlacementId] name, in enum order (deterministic). */
    private fun placementJson(placement: Map<PlacementId, Double>): String {
        val sb = StringBuilder()
        sb.append("{")
        PlacementId.entries.forEachIndexed { index, id ->
            if (index > 0) sb.append(",")
            sb.append(jsonKey(id.name)).append(numberJson(placement.getValue(id)))
        }
        sb.append("}")
        return sb.toString()
    }

    /** Signals as a JSON object keyed by [SignalId] name; only present signals appear, in enum order. */
    private fun signalsJson(signals: Map<SignalId, Double>): String {
        val sb = StringBuilder()
        sb.append("{")
        var first = true
        for (id in SignalId.entries) {
            val value = signals[id] ?: continue
            if (!first) sb.append(",")
            first = false
            sb.append(jsonKey(id.name)).append(numberJson(value))
        }
        sb.append("}")
        return sb.toString()
    }

    private fun stoppedText(session: Session): String {
        val end = session.endedAt ?: return IN_PROGRESS
        return clockFormatter.format(end)
    }

    private fun durationText(session: Session): String {
        val end = session.endedAt ?: return IN_PROGRESS
        val seconds = JavaDuration.between(session.startedAt, end).seconds
        return seconds.toString() + SECONDS_SUFFIX
    }

    private fun jsonKey(name: String): String = jsonString(name) + ":"

    /** Canonical JSON number: integral doubles render without a trailing `.0`. */
    private fun numberJson(value: Double): String {
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) asLong.toString() else value.toString()
    }

    /** Minimal JSON string escaping for the fields this exporter emits. */
    private fun jsonString(value: String): String {
        val sb = StringBuilder()
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        /** Header wall-clock pattern for the Session start/stop times. */
        const val CLOCK_PATTERN: String = "yyyy-MM-dd HH:mm:ss"

        /** First line of the text export. */
        const val TITLE_LINE: String = "Paranormal Writer — Session"
        const val STARTED_LABEL: String = "Started: "
        const val STOPPED_LABEL: String = "Stopped: "
        const val DURATION_LABEL: String = "Duration: "
        const val DRAWINGS_LABEL: String = "Drawings: "
        const val DRAWINGS_HEADING: String = "Drawings"
        const val MARKS_HEADING: String = "Marks"

        /** Word prefixing a Drawing's index in the text summary. */
        const val DRAWING_WORD: String = "Drawing "

        /** Shown under a heading with no entries. */
        const val NONE_PLACEHOLDER: String = "(none)"

        /** Shown for a Session that was never finalized. */
        const val IN_PROGRESS: String = "in progress"

        /** Appended to the whole-second duration count. */
        const val SECONDS_SUFFIX: String = "s"

        /** Appended to a Drawing's stroke count in the text summary. */
        const val STROKES_SUFFIX: String = " strokes"

        /** Separates fields within a text-summary entry. */
        const val ENTRY_SEPARATOR: String = " — "

        /** Line terminator in the text export. */
        const val LINE_BREAK: String = "\n"

        /** JSON literal for an absent value. */
        const val JSON_NULL: String = "null"

        // JSON field names (no magic strings).
        const val KEY_SESSION_ID: String = "sessionId"
        const val KEY_STARTED_AT: String = "startedAt"
        const val KEY_ENDED_AT: String = "endedAt"
        const val KEY_DRAWING_COUNT: String = "drawingCount"
        const val KEY_CAPTURES: String = "captures"
        const val KEY_STROKES: String = "strokes"
        const val KEY_MARKS: String = "marks"
        const val KEY_DRAWING_INDEX: String = "drawingIndex"
        const val KEY_START_OFFSET_MS: String = "startOffsetMs"
        const val KEY_END_OFFSET_MS: String = "endOffsetMs"
        const val KEY_IMAGE: String = "image"
        const val KEY_FORMAT: String = "format"
        const val KEY_WIDTH: String = "width"
        const val KEY_HEIGHT: String = "height"
        const val KEY_STROKE_COUNT: String = "strokeCount"
        const val KEY_SIGNALS: String = "signals"
        const val KEY_ACTIVITY: String = "activityLevel"
        const val KEY_STROKE_ID: String = "strokeId"
        const val KEY_OFFSET_MS: String = "offsetMs"
        const val KEY_BANK_INDEX: String = "bankIndex"
        const val KEY_PLACEMENT: String = "placement"
        const val KEY_NOTE: String = "note"
    }
}
