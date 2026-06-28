package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.SessionId

/**
 * Pure naming + MIME constants and file-name derivation for the share bundle
 * (F-005), kept out of the Android share adapter so they are gated to 100%. No
 * magic strings in [SessionShareLauncher].
 *
 * The Writer bundle is: a human-readable **text** summary, a machine-readable
 * **JSON** of the Stroke Log + Captures + Marks, and the **Drawing PNGs**
 * (one per Capture).
 */
object ExportArtifacts {

    /** MIME type of the human-readable summary artifact. */
    const val TEXT_MIME: String = "text/plain"

    /** MIME type of the machine-readable Stroke-Log/Marks artifact. */
    const val JSON_MIME: String = "application/json"

    /** MIME type of each exported Drawing image. */
    const val IMAGE_MIME: String = "image/png"

    /** Wildcard MIME used on the multi-type (text + json + PNGs) share. */
    const val BUNDLE_MIME: String = "*/*"

    /** File extension of the text summary. */
    const val TEXT_EXTENSION: String = "txt"

    /** File extension of the JSON. */
    const val JSON_EXTENSION: String = "json"

    /** File extension of each Drawing image. */
    const val IMAGE_EXTENSION: String = "png"

    /** Prefix of every exported file name. */
    const val FILE_PREFIX: String = "session-"

    /** Infix between the session id and a Drawing's index in an image file name. */
    const val DRAWING_INFIX: String = "-drawing-"

    /** Separator between the file stem and its extension. */
    private const val EXTENSION_SEPARATOR: String = "."

    /** The text summary file name for [session], e.g. `session-abc.txt`. */
    fun textFileName(session: SessionId): String =
        FILE_PREFIX + session.value + EXTENSION_SEPARATOR + TEXT_EXTENSION

    /** The JSON file name for [session], e.g. `session-abc.json`. */
    fun jsonFileName(session: SessionId): String =
        FILE_PREFIX + session.value + EXTENSION_SEPARATOR + JSON_EXTENSION

    /**
     * The image file name for [session]'s Drawing [drawingIndex], e.g.
     * `session-abc-drawing-0.png`.
     */
    fun imageFileName(session: SessionId, drawingIndex: Int): String =
        FILE_PREFIX + session.value + DRAWING_INFIX + drawingIndex + EXTENSION_SEPARATOR + IMAGE_EXTENSION

    /**
     * The share-sheet MIME for an export: [TEXT_MIME] for a text-and-JSON-only
     * bundle (both are textual), [BUNDLE_MIME] when Drawing PNGs are included.
     */
    fun shareMime(hasImages: Boolean): String = if (hasImages) BUNDLE_MIME else TEXT_MIME
}
