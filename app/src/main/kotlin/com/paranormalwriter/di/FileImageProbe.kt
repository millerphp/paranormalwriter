package com.paranormalwriter.di

import android.graphics.BitmapFactory
import com.paranormalwriter.feature.review.ImageProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * App-layer [ImageProbe] adapter (F-005): reports whether a Capture's saved PNG
 * exists at its locator and whether it decodes to a valid image. A thin framework
 * adapter — the Review *state* decision (AVAILABLE / MISSING / CORRUPT and the
 * Stroke-Log re-render fallback) is the pure
 * [com.paranormalwriter.feature.review.ReviewStateAssembler]; this only reports
 * existence + decodability.
 *
 * Decoding uses `BitmapFactory` with `inJustDecodeBounds` so a corrupt file is
 * detected without allocating the full bitmap (it yields non-positive bounds).
 */
class FileImageProbe : ImageProbe {

    override suspend fun exists(location: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(location)
        file.exists() && file.length() > 0L
    }

    override suspend fun readable(location: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(location)
        if (!file.exists() || file.length() == 0L) return@withContext false
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        options.outWidth > 0 && options.outHeight > 0
    }
}
