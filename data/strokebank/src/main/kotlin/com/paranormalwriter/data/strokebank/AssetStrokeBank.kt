package com.paranormalwriter.data.strokebank

import android.content.res.AssetManager
import com.paranormalwriter.core.domain.StrokeBank

/**
 * Loads the bundled, packed Stroke Bank asset (ADR 015) into an
 * [InMemoryStrokeBank]. Thin Android adapter — all decode logic lives in the
 * gated codec. The analog of `../ParanormalVoice`'s `AssetWordBank`.
 */
object AssetStrokeBank {
    const val ASSET_PATH: String = "strokebank/strokes.bin"

    fun load(assets: AssetManager, path: String = ASSET_PATH): StrokeBank =
        InMemoryStrokeBank(assets.open(path).use { it.readBytes() })
}
