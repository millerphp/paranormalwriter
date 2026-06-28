package com.paranormalwriter.data.strokebank

import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeBankCodec
import com.paranormalwriter.core.domain.StrokePrimitive

/**
 * In-memory [StrokeBank] over the packed asset bytes (ADR 010/015). Pure logic —
 * validates the header once at construction and decodes primitives in O(1) by
 * index via [StrokeBankCodec]. The analog of `../ParanormalVoice`'s
 * `InMemoryWordBank`.
 */
class InMemoryStrokeBank(private val bytes: ByteArray) : StrokeBank {

    override val size: Int = StrokeBankCodec.count(bytes) // also validates the header

    override fun primitiveAt(index: Int): StrokePrimitive = StrokeBankCodec.primitiveAt(bytes, index)
}
