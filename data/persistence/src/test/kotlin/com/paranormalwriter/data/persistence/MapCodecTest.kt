package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Test

class MapCodecTest {

    @Test
    fun `signals round-trip losslessly`() {
        val map = mapOf(
            SignalId.LIGHT to 0.25,
            SignalId.AUDIO_RMS to 0.5,
        )
        val encoded = MapCodec.encode(map)
        assertEquals("LIGHT=0.25;AUDIO_RMS=0.5", encoded)
        assertEquals(map, MapCodec.decode(encoded, SignalId::valueOf))
    }

    @Test
    fun `placement round-trips losslessly across all keys`() {
        val map = PlacementId.entries.withIndex().associate { (i, p) -> p to i / 10.0 }
        val encoded = MapCodec.encode(map)
        assertEquals(map, MapCodec.decode(encoded, PlacementId::valueOf))
    }

    @Test
    fun `empty map encodes to empty string and decodes back`() {
        assertEquals("", MapCodec.encode(emptyMap<SignalId, Double>()))
        assertEquals(emptyMap<SignalId, Double>(), MapCodec.decode("", SignalId::valueOf))
    }

    @Test
    fun `single entry round-trips`() {
        val map = mapOf(SignalId.MAGNETOMETER_MAGNITUDE to 0.875)
        assertEquals(map, MapCodec.decode(MapCodec.encode(map), SignalId::valueOf))
    }
}
