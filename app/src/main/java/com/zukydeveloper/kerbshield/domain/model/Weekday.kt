package com.zukydeveloper.kerbshield.domain.model

import java.time.DayOfWeek
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * iOS `Calendar` weekday numbering: 1 = Sunday ... 7 = Saturday.
 * The raw value is also the persistence value so fixtures mirror the iOS enum.
 */
@Serializable(with = WeekdaySerializer::class)
enum class Weekday(val calendarValue: Int) {
    SUNDAY(1),
    MONDAY(2),
    TUESDAY(3),
    WEDNESDAY(4),
    THURSDAY(5),
    FRIDAY(6),
    SATURDAY(7);

    val dayOfWeek: DayOfWeek
        get() = if (calendarValue == 1) DayOfWeek.SUNDAY else DayOfWeek.of(calendarValue - 1)

    companion object {
        fun from(dayOfWeek: DayOfWeek): Weekday = entries.first { it.dayOfWeek == dayOfWeek }

        fun fromCalendarValue(value: Int): Weekday? =
            entries.firstOrNull { it.calendarValue == value }
    }
}

/** Persists the iOS calendar value (1 = Sunday) instead of the enum name. */
object WeekdaySerializer : KSerializer<Weekday> {
    override val descriptor =
        PrimitiveSerialDescriptor("Weekday", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Weekday) {
        encoder.encodeInt(value.calendarValue)
    }

    override fun deserialize(decoder: Decoder): Weekday {
        val value = decoder.decodeInt()
        return Weekday.fromCalendarValue(value)
            ?: throw SerializationException("Unknown weekday value: $value")
    }
}
