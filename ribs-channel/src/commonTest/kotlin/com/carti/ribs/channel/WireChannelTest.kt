package com.carti.ribs.channel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 화면 레지스트리와 render 합치기(carti-RIBs-Swift `RIBsChannel`, #54와 같은 규칙). */
class WireChannelTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }

    @Test
    fun mountSendsMountAndRenderSendsStateSnapshot() {
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {}

        screen.render(CounterState(count = 1))

        assertEquals(
            listOf(
                ChannelMessage.Mount(screenId = screen.screenId, feature = "Counter"),
                ChannelMessage.Render(screen.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(1))),
            ),
            sent,
        )
    }

    @Test
    fun screensGetDistinctIdsAndParentSlot() {
        val parent = channel.mount("Root", CounterState.serializer(), CounterAction.serializer()) {}
        val child = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer(), parentId = parent.screenId, slot = "content") {}

        assertTrue(parent.screenId != child.screenId)
        assertEquals(ChannelMessage.Mount(child.screenId, "Counter", parent.screenId, "content"), sent.last())
    }

    @Test
    fun actionIsDecodedAndDeliveredToItsScreen() {
        val received = mutableListOf<CounterAction>()
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) { received += it }

        channel.receive(action(screen.screenId, """{"kind":"add","amount":2}"""))

        assertEquals(listOf<CounterAction>(CounterAction.Add(2)), received)
    }

    @Test
    fun actionsForUnknownOrUnmountedScreensAreDropped() {
        val received = mutableListOf<CounterAction>()
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) { received += it }
        screen.unmount()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))
        channel.receive(action("never-mounted", """{"kind":"reset"}"""))

        assertTrue(received.isEmpty())
        assertEquals(ChannelMessage.Unmount(screen.screenId), sent.last())
    }

    @Test
    fun rendersDuringOneActionAreCoalescedToTheLastState() {
        lateinit var screen: ChannelScreen<CounterState>
        var count = 0
        screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {
            repeat(3) { screen.render(CounterState(++count)) }
        }
        sent.clear()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Render(screen.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(3)))), sent)
    }

    @Test
    fun renderBeforeUnmountInSameActionIsDropped() {
        lateinit var screen: ChannelScreen<CounterState>
        screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {
            screen.render(CounterState(9))
            screen.unmount()
        }
        sent.clear()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount(screen.screenId)), sent)
    }

    @Test
    fun renderOfAnotherScreenDuringActionIsAlsoHeldAndFailedActionStillFlushes() {
        val other = channel.mount("Other", CounterState.serializer(), CounterAction.serializer()) {}
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {
            other.render(CounterState(7))
            assertTrue(sent.none { it is ChannelMessage.Render }, "render must wait until the action ends")
            error("boom")
        }
        sent.clear()

        assertFailsWith<IllegalStateException> { channel.receive(action(screen.screenId, """{"kind":"reset"}""")) }

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Render(other.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(7)))), sent)
    }

    @Test
    fun renderAfterUnmountIsAContractViolation() {
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {}
        screen.unmount()

        assertFailsWith<IllegalStateException> { screen.render(CounterState(1)) }
    }

    @Test
    fun malformedActionAndCoreOnlyOpsFromShellAreErrors() {
        val screen = channel.mount("Counter", CounterState.serializer(), CounterAction.serializer()) {}

        assertFailsWith<WireDecodingException> { channel.receive(action(screen.screenId, """{"kind":"explode"}""")) }
        assertFailsWith<WireDecodingException> { channel.receive(ChannelMessage.encode(ChannelMessage.Unmount(screen.screenId))) }
    }

    private fun action(screenId: String, json: String) = """{"v":1,"op":"action","screenId":"$screenId","action":$json}"""
}

@Serializable
private data class CounterState(val count: Int)

@Serializable
private sealed interface CounterAction {
    @Serializable
    @SerialName("add")
    data class Add(val amount: Int) : CounterAction

    @Serializable
    @SerialName("reset")
    data object Reset : CounterAction
}
