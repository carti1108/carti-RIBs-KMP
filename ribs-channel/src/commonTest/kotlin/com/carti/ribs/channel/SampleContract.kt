package com.carti.ribs.channel

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

// carti-RIBs-Swift Tests/BridgeGenFixtures/Sample/Interface/SampleInterface.swift(b2f2239)와 같은 계약.
// 타입 표는 ADR-0020: Swift Int·Int32 → Int, Int8 → Byte, Int16 → Short, UInt8/16/32 → UByte/UShort/UInt,
// Int64/UInt64 → Long/ULong, Date → WireEpochMillis Long, Decimal → WireDecimal, URL·UUID·Data → WireUrl·WireUuid·WireBytes String.
// sealed 하위 타입에는 @SerialName을 붙이지 않는다. kind는 타입 이름의 첫 글자를 소문자로 바꾼 값이다.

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
    @WireRawString("email")
    email,

    @WireRawString("push_notification")
    push,
}

@Serializable
enum class Mood { calm, busy }

@Serializable
data class Tag(val name: String, val color: UByte)

@Serializable
sealed interface Badge {
    @Serializable
    data object None : Badge

    @Serializable
    data class Count(val value: Int) : Badge

    @Serializable
    data class Label(val text: String, @Serializable(with = WireEpochMillis::class) val until: Long?) : Badge
}

@Serializable
data class Page<Item>(val items: List<Item>, val nextCursor: String?)

@Serializable
sealed interface Expr {
    @Serializable
    data class Number(val value: Int) : Expr

    @Serializable
    data class Sum(val value: List<Expr>) : Expr

    @Serializable
    data class Negate(val value: Expr) : Expr
}

@Serializable
data class Folder(val name: String, val children: List<Folder>)

@Serializable
sealed interface FetchError {
    @Serializable
    data object Denied : FetchError

    @Serializable
    data class NotFound(val path: String) : FetchError
}

@Serializable
sealed interface FetchResult {
    @Serializable
    data class Success(val value: Tag) : FetchResult

    @Serializable
    data class Failure(val error: FetchError) : FetchResult

    @Serializable
    data class Transport(val message: String) : FetchResult
}

@Serializable
sealed interface SaveResult {
    @Serializable
    data object Success : SaveResult

    @Serializable
    data class Failure(val error: FetchError) : SaveResult

    @Serializable
    data class Transport(val message: String) : SaveResult
}

/** 셸 기능 오류. 셸이 보내면 연관값이 없어도 `{"kind": …}` 객체다(ADR-0023). */
@Serializable
sealed interface SampleShellError {
    @Serializable
    data object Denied : SampleShellError

    @Serializable
    data class Offline(val reason: String) : SampleShellError

    @Serializable
    data object Cancelled : SampleShellError
}

@Serializable
data class LoadArgs(val key: String)

@Serializable
data class SaveArgs(val tag: Tag, val key: String)

@Serializable
data object CountArgs

val SampleLoad = ShellMethod("load", LoadArgs.serializer(), Tag.serializer().nullable, SampleShellError.serializer())
val SampleSave = ShellMethod("save", SaveArgs.serializer(), Unit.serializer(), SampleShellError.serializer())
val SampleCount = ShellMethod("count", CountArgs.serializer(), Long.serializer(), SampleShellError.serializer())

/** Swift `SampleStorage: ShellProvided`(load·save·count)와 같은 셸 기능의 wire 모양. */
val SampleStorage = ShellCapability("SampleStorage", listOf(SampleLoad, SampleSave, SampleCount))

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
    @Serializable(with = WireUrl::class) val link: String,
    @Serializable(with = WireUuid::class) val id: String,
    @Serializable(with = WireBytes::class) val blob: String,
    val tags: List<Tag>,
    val labels: Set<String>,
    val counts: Map<String, Int>,
    val nested: Map<String, List<Tag?>>,
    @Serializable(with = WireUrl::class) val optionalLink: String?,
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
    data object Refresh : SampleViewAction

    @Serializable
    data class Pick(
        @Serializable(with = WireUuid::class) val id: String,
        @Serializable(with = WireEpochMillis::class) val at: Long,
    ) : SampleViewAction

    @Serializable
    data class SetPriority(val value: Priority) : SampleViewAction

    @Serializable
    data class SetChannel(val value: Channel) : SampleViewAction

    @Serializable
    data class Update(val tags: List<Tag>, val counts: Map<String, Int>?) : SampleViewAction

    @Serializable
    data class Upload(@Serializable(with = WireBytes::class) val value: String) : SampleViewAction

    @Serializable
    data class Open(@Serializable(with = WireUrl::class) val value: String) : SampleViewAction

    @Serializable
    data class Mark(val arg0: Badge, val labels: Set<String>) : SampleViewAction

    @Serializable
    data class Resize(val width: UShort, val height: Byte, val scale: Float) : SampleViewAction

    @Serializable
    data class Transfer(val amount: WireDecimal, val to: Long) : SampleViewAction

    @Serializable
    data class Seek(val offset: Int) : SampleViewAction

    @Serializable
    data class LoadPage(val value: Page<Tag>) : SampleViewAction

    @Serializable
    data class Evaluate(val value: Expr) : SampleViewAction

    @Serializable
    data class Browse(val value: Folder) : SampleViewAction

    @Serializable
    data class Fetched(val value: FetchResult) : SampleViewAction

    @Serializable
    data class Saved(val value: SaveResult) : SampleViewAction
}
