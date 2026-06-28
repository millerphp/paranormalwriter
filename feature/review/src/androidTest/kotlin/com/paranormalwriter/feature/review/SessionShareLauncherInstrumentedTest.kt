package com.paranormalwriter.feature.review

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paranormalwriter.core.domain.SessionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device test for the share adapter (F-005): the assembled [SessionExport] is
 * written to the share cache and an `ACTION_SEND_MULTIPLE` chooser is launched
 * carrying the text summary, the JSON, and the Drawing PNGs. The launcher is
 * EXCLUDED from the JaCoCo gate — this exercises it on device. Not run in this
 * milestone (device in use); compiles for CI.
 */
@RunWith(AndroidJUnit4::class)
class SessionShareLauncherInstrumentedTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val authority = context.packageName + ".fileprovider"
    private val session = SessionId("s-1")

    @Test
    fun shares_text_json_and_images_as_send_multiple() {
        val pngDir = File(context.cacheDir, "captures").apply { mkdirs() }
        val png = File(pngDir, "drawing-0.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val export = SessionExport(
            summaryText = "summary",
            bundleJson = "{}",
            imageLocations = listOf(png.absolutePath),
        )

        val chooser = SessionShareLauncher(context, authority).share(session, export)

        assertNotNull(chooser)
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_SEND_MULTIPLE, inner?.action)
        assertEquals(ExportArtifacts.BUNDLE_MIME, inner?.type)

        val shareDir = File(context.cacheDir, SessionShareLauncher.SHARE_DIR)
        assertTrue(File(shareDir, ExportArtifacts.textFileName(session)).exists())
        assertTrue(File(shareDir, ExportArtifacts.jsonFileName(session)).exists())
    }

    @Test
    fun shares_text_only_when_no_images() {
        val export = SessionExport(summaryText = "summary", bundleJson = "{}", imageLocations = emptyList())

        val chooser = SessionShareLauncher(context, authority).share(session, export)

        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_SEND, inner?.action)
        assertEquals(ExportArtifacts.TEXT_MIME, inner?.type)
    }
}
