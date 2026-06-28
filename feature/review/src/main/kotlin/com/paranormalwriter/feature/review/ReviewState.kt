package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import kotlin.time.Duration

/**
 * The image availability of one Capture (Drawing) under Review (F-005 behavior 5).
 * The Review UI surfaces each case explicitly — a missing/corrupt image is never
 * silent; the Drawing can still be re-rendered from its Stroke Log segment.
 */
enum class ImageAvailability {
    /** A readable image file is present; the saved PNG can be shown directly. */
    AVAILABLE,

    /** No image file exists at the locator. Re-render from the Stroke Log. */
    MISSING,

    /** A file exists but is corrupt/undecodable. Re-render from the Stroke Log. */
    CORRUPT,
}

/**
 * The probe an adapter implements to locate/validate a Capture's saved image
 * (the actual decode is the adapter; the *decision* is pure). [exists] reports a
 * file at the locator; [readable] reports it decodes — together they distinguish
 * [ImageAvailability.MISSING] from [ImageAvailability.CORRUPT].
 */
interface ImageProbe {

    /** True when a file exists at [location] (readable or not). */
    suspend fun exists(location: String): Boolean

    /** True when the file at [location] decodes to a valid image. */
    suspend fun readable(location: String): Boolean
}

/**
 * One Drawing in the Review gallery (F-005 behavior 1): the [Capture] metadata +
 * readings, its [availability], and whether the UI must fall back to re-rendering
 * the Drawing from its Stroke Log segment ([renderFromStrokeLog]).
 */
data class GalleryItem(
    val capture: Capture,
    val availability: ImageAvailability,
) {
    /** True when the saved image is unusable and the Drawing must be re-rendered. */
    val renderFromStrokeLog: Boolean get() = availability != ImageAvailability.AVAILABLE
}

/**
 * One Mark aligned to its nearest Capture on the shared time base (F-005 behavior 4).
 * [galleryIndex] is the index into [ReviewModel.gallery] of the nearest Capture, or
 * [StrokeAlignment.NONE] when the Session has no Captures.
 */
data class AlignedMark(
    val mark: Mark,
    val galleryIndex: Int,
)

/**
 * The assembled, immutable model the Review screen renders (F-005): the [Session],
 * its ordered [gallery] of Captures, its [marks] (ordered by offset, each aligned
 * to its nearest Capture). [found] is false when the Session id is unknown.
 */
data class ReviewModel(
    val session: Session?,
    val gallery: List<GalleryItem>,
    val marks: List<AlignedMark>,
) {
    val found: Boolean get() = session != null

    /** True when the Session has no Captures — a valid empty Review (F-005). */
    val isEmpty: Boolean get() = gallery.isEmpty()
}

/**
 * Assembles a [ReviewModel] from the persistence contracts (DIP) — the pure
 * decision logic of F-005 Review state: gallery ordering, per-Capture image
 * availability (missing/corrupt fallback), and aligning each Mark to its nearest
 * Capture on the time base. The probe performs the framework-level existence
 * check / decode; this class decides the [ImageAvailability]. Gated to 100% with
 * fakes.
 *
 * @param sessionStore reads Session metadata + Marks (ADR 003).
 * @param captureStore reads the Capture Log (ADR 003).
 * @param imageProbe locates/validates each saved image (thin adapter).
 */
class ReviewStateAssembler(
    private val sessionStore: SessionStore,
    private val captureStore: CaptureStore,
    private val imageProbe: ImageProbe,
) {

    /**
     * The [ReviewModel] for [session]. An unknown Session yields a not-[ReviewModel.found]
     * model with an empty gallery and no marks. Captures are ordered by
     * [Capture.startOffset]; each Capture's image availability is decided as:
     * - the probe reads it → [ImageAvailability.AVAILABLE];
     * - the file exists but does not decode → [ImageAvailability.CORRUPT];
     * - no file at the locator → [ImageAvailability.MISSING].
     * Each Mark is aligned to the nearest Capture by [Capture.startOffset].
     */
    suspend fun assemble(session: SessionId): ReviewModel {
        val found = sessionStore.list().firstOrNull { it.id == session }
        if (found == null) {
            return ReviewModel(session = null, gallery = emptyList(), marks = emptyList())
        }
        val log: CaptureLog = captureStore.captureLogOf(session)
        val ordered = log.captures.sortedBy { it.startOffset }
        val gallery = ordered.map { GalleryItem(it, availabilityOf(it)) }
        val starts: List<Duration> = ordered.map { it.startOffset }
        val marks = sessionStore.marksOf(session).map { mark ->
            AlignedMark(mark, nearestCaptureIndex(mark.offset, starts))
        }
        return ReviewModel(session = found, gallery = gallery, marks = marks)
    }

    private suspend fun availabilityOf(capture: Capture): ImageAvailability {
        if (imageProbe.readable(capture.imageLocation)) return ImageAvailability.AVAILABLE
        return if (imageProbe.exists(capture.imageLocation)) {
            ImageAvailability.CORRUPT
        } else {
            ImageAvailability.MISSING
        }
    }

    /**
     * The index of the [starts] entry nearest [offset], or [StrokeAlignment.NONE]
     * when [starts] is empty. Ties resolve to the earlier Capture.
     */
    private fun nearestCaptureIndex(offset: Duration, starts: List<Duration>): Int {
        if (starts.isEmpty()) return StrokeAlignment.NONE
        var bestIndex = 0
        var bestDistance = absDistance(offset, starts[0])
        for (index in 1 until starts.size) {
            val distance = absDistance(offset, starts[index])
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return bestIndex
    }

    private fun absDistance(a: Duration, b: Duration): Duration = if (a >= b) a - b else b - a
}
