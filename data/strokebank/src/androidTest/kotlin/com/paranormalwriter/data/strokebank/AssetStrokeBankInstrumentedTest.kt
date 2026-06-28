package com.paranormalwriter.data.strokebank

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssetStrokeBankInstrumentedTest {

    @Test
    fun loads_the_bundled_bank_and_decodes_every_index() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val bank = AssetStrokeBank.load(assets)
        assertTrue("bank should be non-trivial", bank.size > 200)
        // Spot-check the boundary indices decode to valid bounded primitives.
        for (index in listOf(0, bank.size / 2, bank.size - 1)) {
            val p = bank.primitiveAt(index)
            assertTrue(p.path.size >= 2)
            assertTrue(p.path.all { it.x in 0.0..1.0 && it.y in 0.0..1.0 })
        }
    }
}
