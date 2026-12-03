package com.carti.ribs.channel

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlin.test.Test
import kotlin.test.assertEquals

/** fixtures/wire/values: 디코딩한 뒤 다시 인코딩하면 원본과 같은 JSON 값이어야 한다(키 순서·공백 무시). */
class WireValuesFixtureTest {
    @Test
    fun stateRoundTripsToSameJson() {
        val original = Json.parseToJsonElement(WireFixtures.text("values/SampleViewState.json"))

        val state = Wire.decodeFromJsonElement(SampleViewState.serializer(), original)

        assertJsonValueEquals(original, Wire.encodeToJsonElement(SampleViewState.serializer(), state))
    }

    @Test
    fun stateDecodesToExpectedKotlinValues() {
        val state = Wire.decodeFromString(SampleViewState.serializer(), WireFixtures.text("values/SampleViewState.json"))

        assertEquals(9_000_000_000L, state.big)
        assertEquals(ULong.MAX_VALUE, state.huge)
        assertEquals(1_700_000_000_123L, state.createdAt)
        assertEquals(Priority.normal, state.priority)
        assertEquals(Channel.push, state.channel)
        assertEquals(Badge.Label("새 글", null), state.badge)
        assertEquals(listOf(Badge.None, Badge.Count(3)), state.history)
        assertEquals(mapOf(-1L to Tag("neg", 9u), 9_000_000_000L to Tag("swift", 3u)), state.byId)
        assertEquals(mapOf(Priority.low to "low", Priority.high to "high"), state.byPriority)
        assertEquals("12345678901234567890.123", state.amount.text)
        assertEquals("줄\n바꿈 \"따옴표\"", state.title)
    }

    @Test
    fun everyActionRoundTripsToSameJson() {
        val original = Json.parseToJsonElement(WireFixtures.text("values/SampleViewAction.json")) as JsonArray
        val serializer = ListSerializer(SampleViewAction.serializer())

        val actions = Wire.decodeFromJsonElement(serializer, original)

        assertEquals(original.size, actions.size)
        assertEquals(SampleViewAction.Refresh, actions[0])
        assertEquals(SampleViewAction.Saved(SaveResult.Failure(FetchError.Denied)), actions.last())
        assertJsonValueEquals(original, Wire.encodeToJsonElement(serializer, actions))
    }

    @Test
    fun adr0040ActionsDecodeToExpectedKotlinValues() {
        val actions = Wire.decodeFromString(
            ListSerializer(SampleViewAction.serializer()),
            WireFixtures.text("values/SampleViewAction.json"),
        )

        assertEquals(
            listOf(
                SampleViewAction.Seek(Int.MIN_VALUE),
                SampleViewAction.Seek(Int.MAX_VALUE),
                SampleViewAction.LoadPage(Page(listOf(Tag("a", 1u)), "c2")),
                SampleViewAction.LoadPage(Page(emptyList(), null)),
                SampleViewAction.Evaluate(Expr.Sum(listOf(Expr.Number(1), Expr.Negate(Expr.Number(2))))),
                SampleViewAction.Browse(Folder("root", listOf(Folder("a", listOf(Folder("b", emptyList())))))),
                SampleViewAction.Fetched(FetchResult.Success(Tag("swift", 3u))),
                SampleViewAction.Fetched(FetchResult.Failure(FetchError.Denied)),
                SampleViewAction.Fetched(FetchResult.Failure(FetchError.NotFound("/todos/9"))),
                SampleViewAction.Fetched(FetchResult.Transport("offline")),
                SampleViewAction.Saved(SaveResult.Success),
                SampleViewAction.Saved(SaveResult.Failure(FetchError.Denied)),
            ),
            actions.takeLast(12),
        )
    }

    @Test
    fun voidSuccessIgnoresValueWhenPresent() {
        val result = Wire.decodeFromString(SaveResult.serializer(), """{"kind":"success","value":1}""")

        assertEquals(SaveResult.Success, result)
        assertJsonValueEquals(
            Json.parseToJsonElement("""{"kind":"success"}"""),
            Wire.encodeToJsonElement(SaveResult.serializer(), result),
        )
    }
}
