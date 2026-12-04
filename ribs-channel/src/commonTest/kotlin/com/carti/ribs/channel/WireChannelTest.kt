package com.carti.ribs.channel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 화면 레지스트리, 화면 트리(#26), render 합치기(carti-RIBs-Swift `RIBsChannel`, #46·#54와 같은 규칙). */
class WireChannelTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }

    @Test
    fun mountSendsMountAndRenderSendsStateSnapshot() {
        val screen = rootScreen("Counter") {}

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
        val parent = rootScreen("Root")
        val child = childScreen("Counter", parent, "content")

        assertTrue(parent.screenId != child.screenId)
        assertEquals(ChannelMessage.Mount(child.screenId, "Counter", parent.screenId, "content"), sent.last())
    }

    @Test
    fun screenIsMountedOnlyWhenActiveAndPlaced() {
        val screen = channel.screen("Counter", CounterState.serializer(), CounterAction.serializer()) {}
        screen.setActive(true)
        assertEquals(emptyList(), sent)

        screen.placeAtRoot()

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Mount(screen.screenId, "Counter")), sent)
        assertTrue(screen.isMounted)
    }

    @Test
    fun stateRenderedBeforeMountIsSentRightAfterMount() {
        val screen = channel.screen("Counter", CounterState.serializer(), CounterAction.serializer()) {}
        screen.render(CounterState(4))
        assertEquals(emptyList(), sent)

        screen.placeAtRoot()
        screen.setActive(true)

        assertEquals(listOf(ChannelMessage.Mount(screen.screenId, "Counter"), render(screen, 4)), sent)
    }

    @Test
    fun childrenWaitForParentAndMountInCreationOrder() {
        val parent = channel.screen("Root", CounterState.serializer(), CounterAction.serializer()) {}
        val first = childScreen("A", parent, "main")
        val second = childScreen("B", parent, "aside")
        assertEquals(emptyList(), sent)

        parent.placeAtRoot()
        parent.setActive(true)

        assertEquals(
            listOf<ChannelMessage>(
                ChannelMessage.Mount(parent.screenId, "Root"),
                ChannelMessage.Mount(first.screenId, "A", parent.screenId, "main"),
                ChannelMessage.Mount(second.screenId, "B", parent.screenId, "aside"),
            ),
            sent,
        )
    }

    @Test
    fun parentGoingDownUnmountsChildrenDeepestFirstAndComingBackRemountsThemWithLastState() {
        val root = rootScreen("Root")
        val child = childScreen("Child", root, "main")
        val grandchild = childScreen("Grandchild", child, "main")
        child.render(CounterState(5))
        sent.clear()

        root.setActive(false)
        assertEquals(
            listOf<ChannelMessage>(
                ChannelMessage.Unmount(grandchild.screenId),
                ChannelMessage.Unmount(child.screenId),
                ChannelMessage.Unmount(root.screenId),
            ),
            sent,
        )
        assertFalse(child.isMounted)
        sent.clear()

        root.setActive(true)
        assertEquals(
            listOf(
                ChannelMessage.Mount(root.screenId, "Root"),
                ChannelMessage.Mount(child.screenId, "Child", root.screenId, "main"),
                render(child, 5),
                ChannelMessage.Mount(grandchild.screenId, "Grandchild", child.screenId, "main"),
            ),
            sent,
        )
    }

    @Test
    fun movingToAnotherSlotUnmountsThenMountsAtTheNewPlace() {
        val root = rootScreen("Root")
        val child = childScreen("Child", root, "main")
        sent.clear()

        child.placeIn(root.screenId, "aside")

        assertEquals(
            listOf<ChannelMessage>(
                ChannelMessage.Unmount(child.screenId),
                ChannelMessage.Mount(child.screenId, "Child", root.screenId, "aside"),
            ),
            sent,
        )
    }

    @Test
    fun removedScreenIsUnmountedAndGetsNoActions() {
        val received = mutableListOf<CounterAction>()
        val root = rootScreen("Root")
        val child = channel.screen("Child", CounterState.serializer(), CounterAction.serializer()) { received += it }
        child.placeIn(root.screenId, "main")
        child.setActive(true)
        sent.clear()

        child.removeFromParent()
        channel.receive(action(child.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount(child.screenId)), sent)
        assertTrue(received.isEmpty())
    }

    @Test
    fun screenCannotBePlacedInItself() {
        val screen = rootScreen("Root")

        assertFailsWith<IllegalArgumentException> { screen.placeIn(screen.screenId, "main") }
    }

    @Test
    fun closingParentUnmountsChildrenAndTheyWaitForANewParent() {
        val root = rootScreen("Root")
        val child = childScreen("Child", root, "main")
        sent.clear()

        root.close()
        val newRoot = rootScreen("Root")
        child.placeIn(newRoot.screenId, "main")

        assertEquals(
            listOf<ChannelMessage>(
                ChannelMessage.Unmount(child.screenId),
                ChannelMessage.Unmount(root.screenId),
                ChannelMessage.Mount(newRoot.screenId, "Root"),
                ChannelMessage.Mount(child.screenId, "Child", newRoot.screenId, "main"),
            ),
            sent,
        )
    }

    @Test
    fun screenMountedDuringAnActionGetsItsCoalescedRenderAfterMount() {
        lateinit var child: ChannelScreen<CounterState>
        val root = rootScreen("Root") {
            child.render(CounterState(1))
            child.setActive(true)
            child.render(CounterState(2))
        }
        child = channel.screen("Child", CounterState.serializer(), CounterAction.serializer()) {}
        child.placeIn(root.screenId, "main")
        sent.clear()

        channel.receive(action(root.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf(ChannelMessage.Mount(child.screenId, "Child", root.screenId, "main"), render(child, 2)), sent)
    }

    @Test
    fun actionIsDecodedAndDeliveredToItsScreen() {
        val received = mutableListOf<CounterAction>()
        val screen = rootScreen("Counter") { received += it }

        channel.receive(action(screen.screenId, """{"kind":"add","amount":2}"""))

        assertEquals(listOf<CounterAction>(CounterAction.Add(2)), received)
    }

    @Test
    fun actionsForUnknownOrClosedScreensAreDropped() {
        val received = mutableListOf<CounterAction>()
        val screen = rootScreen("Counter") { received += it }
        screen.close()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))
        channel.receive(action("never-mounted", """{"kind":"reset"}"""))

        assertTrue(received.isEmpty())
        assertEquals(ChannelMessage.Unmount(screen.screenId), sent.last())
    }

    @Test
    fun rendersDuringOneActionAreCoalescedToTheLastState() {
        lateinit var screen: ChannelScreen<CounterState>
        var count = 0
        screen = rootScreen("Counter") {
            repeat(3) { screen.render(CounterState(++count)) }
        }
        sent.clear()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Render(screen.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(3)))), sent)
    }

    @Test
    fun renderBeforeCloseInSameActionIsDropped() {
        lateinit var screen: ChannelScreen<CounterState>
        screen = rootScreen("Counter") {
            screen.render(CounterState(9))
            screen.close()
        }
        sent.clear()

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount(screen.screenId)), sent)
    }

    @Test
    fun renderOfAnotherScreenDuringActionIsAlsoHeldAndFailedActionStillFlushes() {
        val other = rootScreen("Other") {}
        val screen = rootScreen("Counter") {
            other.render(CounterState(7))
            assertTrue(sent.none { it is ChannelMessage.Render }, "render must wait until the action ends")
            error("boom")
        }
        sent.clear()

        assertFailsWith<IllegalStateException> { channel.receive(action(screen.screenId, """{"kind":"reset"}""")) }

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Render(other.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(7)))), sent)
    }

    @Test
    fun renderAfterCloseIsAContractViolation() {
        val screen = rootScreen("Counter") {}
        screen.close()

        assertFailsWith<IllegalStateException> { screen.render(CounterState(1)) }
    }

    @Test
    fun malformedActionAndCoreOnlyOpsFromShellAreErrors() {
        val screen = rootScreen("Counter") {}

        assertFailsWith<WireDecodingException> { channel.receive(action(screen.screenId, """{"kind":"explode"}""")) }
        assertFailsWith<WireDecodingException> { channel.receive(ChannelMessage.encode(ChannelMessage.Unmount(screen.screenId))) }
    }

    // --- 재진입(docs/wire-format.md "채널"): 보내는 중이나 액션 처리 중에 온 액션은 큐에 넣고, 바깥 작업이 끝난 뒤 처리한다 ---

    @Test
    fun actionReceivedWhileSendingIsHandledAfterTheSendReturns() {
        val log = mutableListOf<String>()
        lateinit var screen: ChannelScreen<CounterState>
        lateinit var reentrant: WireChannel
        reentrant = WireChannel { text ->
            val message = ChannelMessage.decode(text)
            log += "sent ${message::class.simpleName}"
            if (message is ChannelMessage.Render && log.count { it == "sent Render" } == 1) {
                reentrant.receive(action(screen.screenId, """{"kind":"reset"}"""))
                log += "receive returned"
            }
        }
        screen = reentrant.screen("Counter", CounterState.serializer(), CounterAction.serializer()) { log += "handled $it" }
        screen.placeAtRoot()
        screen.setActive(true)
        log.clear()

        screen.render(CounterState(1))

        assertEquals(listOf("sent Render", "receive returned", "handled Reset"), log)
    }

    @Test
    fun actionReceivedDuringAnActionIsHandledAfterItAndItsRendersFollow() {
        val log = mutableListOf<String>()
        lateinit var screen: ChannelScreen<CounterState>
        screen = rootScreen("Counter") { action ->
            log += "start $action"
            screen.render(CounterState(if (action is CounterAction.Add) action.amount else 0))
            if (action is CounterAction.Add) channel.receive(action(screen.screenId, """{"kind":"reset"}"""))
            log += "end $action"
        }
        sent.clear()

        channel.receive(action(screen.screenId, """{"kind":"add","amount":5}"""))

        assertEquals(listOf("start Add(amount=5)", "end Add(amount=5)", "start Reset", "end Reset"), log)
        assertEquals(listOf(render(screen, 5), render(screen, 0)), sent)
    }

    @Test
    fun queuedActionForAScreenThatWentDownIsDropped() {
        val handled = mutableListOf<CounterAction>()
        lateinit var other: ChannelScreen<CounterState>
        other = rootScreen("Other") { handled += it }
        val screen = rootScreen("Counter") {
            channel.receive(action(other.screenId, """{"kind":"reset"}"""))
            other.close()
        }

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertTrue(handled.isEmpty())
    }

    @Test
    fun malformedActionReceivedWhileBusyFailsAtOnce() {
        lateinit var screen: ChannelScreen<CounterState>
        var error: Throwable? = null
        screen = rootScreen("Counter") {
            error = runCatching { channel.receive(action(screen.screenId, """{"kind":"explode"}""")) }.exceptionOrNull()
        }

        channel.receive(action(screen.screenId, """{"kind":"reset"}"""))

        assertTrue(error is WireDecodingException, "got $error")
    }

    /** 활성이고 맨 위에 놓인 화면. */
    private fun rootScreen(feature: String, onAction: (CounterAction) -> Unit = {}): ChannelScreen<CounterState> =
        channel.screen(feature, CounterState.serializer(), CounterAction.serializer(), onAction).apply {
            placeAtRoot()
            setActive(true)
        }

    /** 활성이고 [parent]의 [slot]에 놓인 화면. */
    private fun childScreen(feature: String, parent: ChannelScreen<*>, slot: String): ChannelScreen<CounterState> =
        channel.screen(feature, CounterState.serializer(), CounterAction.serializer()) {}.apply {
            placeIn(parent.screenId, slot)
            setActive(true)
        }

    private fun render(screen: ChannelScreen<*>, count: Int): ChannelMessage =
        ChannelMessage.Render(screen.screenId, Wire.encodeToJsonElement(CounterState.serializer(), CounterState(count)))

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
