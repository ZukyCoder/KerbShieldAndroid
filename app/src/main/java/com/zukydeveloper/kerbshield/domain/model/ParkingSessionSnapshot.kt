package com.zukydeveloper.kerbshield.domain.model

import java.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * `restrictionStartDate` is called `endDate` in the iOS notification API because it is the end
 * of the allowed window. The semantics are identical: the instant the restriction begins.
 */
@Serializable
data class ParkingSessionSnapshot(
    val rule: ParkingRule? = null,
    @Serializable(with = InstantIsoSerializer::class)
    val restrictionStartDate: Instant? = null,
    @Serializable(with = InstantIsoSerializer::class)
    val sessionStartDate: Instant? = null,
)

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object InstantIsoSerializer : KSerializer<Instant?> {
    override val descriptor =
        PrimitiveSerialDescriptor("java.time.Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant? =
        if (decoder.decodeNotNullMark()) Instant.parse(decoder.decodeString()) else decoder.decodeNull()
}
