package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.SessionId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure tests for the export file-naming + MIME helpers (F-005). Gated to 100%. */
class ExportArtifactsTest {

    private val session = SessionId("abc")

    @Test
    fun `text file name`() {
        assertEquals("session-abc.txt", ExportArtifacts.textFileName(session))
    }

    @Test
    fun `json file name`() {
        assertEquals("session-abc.json", ExportArtifacts.jsonFileName(session))
    }

    @Test
    fun `image file name embeds the drawing index`() {
        assertEquals("session-abc-drawing-0.png", ExportArtifacts.imageFileName(session, 0))
        assertEquals("session-abc-drawing-3.png", ExportArtifacts.imageFileName(session, 3))
    }

    @Test
    fun `share mime is text only without images`() {
        assertEquals(ExportArtifacts.TEXT_MIME, ExportArtifacts.shareMime(hasImages = false))
    }

    @Test
    fun `share mime is wildcard with images`() {
        assertEquals(ExportArtifacts.BUNDLE_MIME, ExportArtifacts.shareMime(hasImages = true))
    }

    @Test
    fun `mime and extension constants are stable`() {
        assertEquals("text/plain", ExportArtifacts.TEXT_MIME)
        assertEquals("application/json", ExportArtifacts.JSON_MIME)
        assertEquals("image/png", ExportArtifacts.IMAGE_MIME)
        assertEquals("*/*", ExportArtifacts.BUNDLE_MIME)
        assertEquals("txt", ExportArtifacts.TEXT_EXTENSION)
        assertEquals("json", ExportArtifacts.JSON_EXTENSION)
        assertEquals("png", ExportArtifacts.IMAGE_EXTENSION)
        assertEquals("session-", ExportArtifacts.FILE_PREFIX)
        assertEquals("-drawing-", ExportArtifacts.DRAWING_INFIX)
    }
}
