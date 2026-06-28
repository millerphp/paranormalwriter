package com.paranormalwriter.feature.review

import kotlin.time.Duration

/**
 * Formats a position on the Session **time base** (a [Duration] offset from
 * `Session.startedAt`, ADR 008) as `mm:ss.mmm` for Review and export (F-005).
 * Pure and deterministic — all field widths and separators are named constants
 * (CLAUDE.md: no magic numbers/strings). Gated to 100%.
 */
object TimeBaseFormat {

    /** Milliseconds in one second. */
    private const val MILLIS_PER_SECOND: Long = 1_000L

    /** Seconds in one minute. */
    private const val SECONDS_PER_MINUTE: Long = 60L

    /** Milliseconds in one minute. */
    private const val MILLIS_PER_MINUTE: Long = MILLIS_PER_SECOND * SECONDS_PER_MINUTE

    /** Zero-padded width of the minutes field. */
    private const val MINUTES_WIDTH: Int = 2

    /** Zero-padded width of the seconds field. */
    private const val SECONDS_WIDTH: Int = 2

    /** Zero-padded width of the milliseconds field. */
    private const val MILLIS_WIDTH: Int = 3

    /** Separator between minutes and seconds. */
    const val FIELD_SEPARATOR: String = ":"

    /** Separator between seconds and milliseconds. */
    const val MILLIS_SEPARATOR: String = "."

    /**
     * [offset] rendered as `mm:ss.mmm`. Minutes are not capped at 60 (a long
     * Session may exceed an hour, e.g. `73:04.250`). A negative offset is clamped
     * to zero — positions never precede the Session start.
     */
    fun format(offset: Duration): String {
        val totalMillis = offset.inWholeMilliseconds.coerceAtLeast(0L)
        val minutes = totalMillis / MILLIS_PER_MINUTE
        val seconds = (totalMillis % MILLIS_PER_MINUTE) / MILLIS_PER_SECOND
        val millis = totalMillis % MILLIS_PER_SECOND
        val mm = minutes.toString().padStart(MINUTES_WIDTH, PAD_CHAR)
        val ss = seconds.toString().padStart(SECONDS_WIDTH, PAD_CHAR)
        val mmm = millis.toString().padStart(MILLIS_WIDTH, PAD_CHAR)
        return "$mm$FIELD_SEPARATOR$ss$MILLIS_SEPARATOR$mmm"
    }

    /** Zero-padding character for each fixed-width field. */
    private const val PAD_CHAR: Char = '0'
}
