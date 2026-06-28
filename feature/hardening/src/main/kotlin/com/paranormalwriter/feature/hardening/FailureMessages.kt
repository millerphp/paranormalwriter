package com.paranormalwriter.feature.hardening

import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureUnavailable
import com.paranormalwriter.feature.review.ImageAvailability

/**
 * A surfaced failure the UI must show the Investigator (M9 — no silent failures,
 * CLAUDE.md). [action] is an optional remediation prompt (e.g. free up storage).
 *
 * @param message the user-facing explanation of what went wrong.
 * @param action an optional next step the user can take, or `null` if none.
 */
data class FailureNotice(
    val message: String,
    val action: String?,
)

/**
 * Pure mapping of every contract failure state to a user-visible [FailureNotice]
 * (M9 audit — Capture write failures F-004, Review image availability F-005).
 *
 * This is the single place that decides *how* a failure is surfaced; the UI only
 * renders the result. Centralizing it keeps the wording consistent and lets the
 * decision be gated to 100% (the framework layers just forward outcomes here).
 * All wording is named — no magic strings.
 */
object FailureMessages {

    /** Prompt shown when a Capture could not be written for lack of storage (F-004). */
    const val FREE_STORAGE_ACTION: String = "Free up device storage so drawings can be saved"

    /**
     * Maps a [CaptureResult] to a [FailureNotice], or `null` when the Drawing was
     * saved ([CaptureResult.Saved] — nothing to surface). An [CaptureResult.Absent]
     * never stops the Session (F-004) but its reason is surfaced to the UI.
     */
    fun forCapture(result: CaptureResult): FailureNotice? = when (result) {
        is CaptureResult.Saved -> null
        is CaptureResult.Absent -> forCaptureUnavailable(result.reason)
    }

    /** Maps a [CaptureUnavailable] reason (F-004) to its user-facing notice. */
    fun forCaptureUnavailable(reason: CaptureUnavailable): FailureNotice = when (reason) {
        CaptureUnavailable.STORAGE_UNAVAILABLE -> FailureNotice(
            message = "There was no storage available to save the drawing; the stroke log was kept.",
            action = FREE_STORAGE_ACTION,
        )
        CaptureUnavailable.ENCODER_ERROR -> FailureNotice(
            message = "The drawing image could not be encoded; the stroke log was kept.",
            action = null,
        )
    }

    /**
     * Maps a Review [ImageAvailability] (F-005) to a notice, or `null` when the
     * saved image is available (nothing to surface). A missing/corrupt image is
     * never fatal — the Drawing is re-rendered from its Stroke Log — but the UI
     * surfaces why the saved PNG was not used.
     */
    fun forImageAvailability(availability: ImageAvailability): FailureNotice? =
        when (availability) {
            ImageAvailability.AVAILABLE -> null
            ImageAvailability.MISSING -> FailureNotice(
                message = "The saved image for this drawing is missing — re-rendered from its strokes.",
                action = null,
            )
            ImageAvailability.CORRUPT -> FailureNotice(
                message = "The saved image for this drawing is unreadable — re-rendered from its strokes.",
                action = null,
            )
        }
}
