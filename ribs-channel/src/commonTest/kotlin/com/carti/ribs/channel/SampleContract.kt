package com.carti.ribs.channel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// carti-RIBs-Swift Tests/BridgeGenFixtures/Sample/Interface/SampleInterface.swift(e36b1ee)와 같은 계약.
// Swift Int·Int32 → Int, Int8 → Byte, Int16 → Short, UInt8/16/32 → UByte/UShort/UInt, Int64/UInt64 → Long/ULong,
// Date → @Serializable(with = WireEpochMillis::class) Long, Decimal → WireDecimal, URL·UUID·Data → String.

@Serializable
enum class Priority {
    @WireRawInt(0)
    low,

    @WireRawInt(5)
    normal,

    @WireRawInt(6)
    high,
}

@Serializable
enum class Channel {
    email,

    @SerialName("push_notification")
    push,
}

@Serializable
enum class Mood { calm, busy }

@Serializable
data class Tag(val name: String, val color: UByte)

@Serializable
sealed interface Badge {
    @Serializable
    @SerialName("none")
    data object None : Badge

    @Serializable
    @SerialName("count")
    data class Count(val value: Int) : Badge

    @Serializable
    @SerialName("label")
    data class Label(val text: String, @Serializable(with = WireEpochMillis::class) val until: Long?) : Badge
}

@Serializable
data class SampleViewState(
    val tiny: Byte,
    val small: Short,
    val medium: Int,
    val big: Long,
    val plain: Int,
    val ubyte: UByte,
    val ushort: UShort,
    val uint: UInt,
    val ratio: Float,
    val score: Double,
    val flag: Boolean,
    val title: String,
    @Serializable(with = WireEpochMillis::class) val createdAt: Long,
    val link: String,
    val id: String,
    val blob: String,
    val tags: List<Tag>,
    val labels: Set<String>,
    val counts: Map<String, Int>,
    val nested: Map<String, List<Tag?>>,
    val optionalLink: String?,
    val priority: Priority,
    val channel: Channel,
    val mood: Mood,
    val badge: Badge,
    val history: List<Badge>,
    val huge: ULong,
    val amount: WireDecimal,
    val byChannel: Map<Channel, Int>,
    val byPriority: Map<Priority, String>,
    val byId: Map<Long, Tag>,
)

@Serializable
sealed interface SampleViewAction {
    @Serializable
    @SerialName("refresh")
    data object Refresh : SampleViewAction

    @Serializable
    @SerialName("pick")
    data class Pick(val id: String, @Serializable(with = WireEpochMillis::class) val at: Long) : SampleViewAction

    @Serializable
    @SerialName("setPriority")
    data class SetPriority(val value: Priority) : SampleViewAction

    @Serializable
    @SerialName("setChannel")
    data class SetChannel(val value: Channel) : SampleViewAction

    @Serializable
    @SerialName("update")
    data class Update(val tags: List<Tag>, val counts: Map<String, Int>?) : SampleViewAction

    @Serializable
    @SerialName("upload")
    data class Upload(val value: String) : SampleViewAction

    @Serializable
    @SerialName("open")
    data class Open(val value: String) : SampleViewAction

    @Serializable
    @SerialName("mark")
    data class Mark(val arg0: Badge, val labels: Set<String>) : SampleViewAction

    @Serializable
    @SerialName("resize")
    data class Resize(val width: UShort, val height: Byte, val scale: Float) : SampleViewAction

    @Serializable
    @SerialName("transfer")
    data class Transfer(val amount: WireDecimal, val to: Long) : SampleViewAction
}
