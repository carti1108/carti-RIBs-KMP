package com.carti.ribs.channel

import com.carti.ribs.ActionListener
import com.carti.ribs.LaunchRouter
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.SlotView
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouter
import com.carti.ribs.mount
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.serialization.Serializable
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** 상태·액션·슬롯 뷰 계약(ADR-0027)을 범용 채널 뷰가 화면별 코드 없이 구현한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class StateChannelViewTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }

    @BeforeTest
    fun setUp() {
        RibCoroutinesConfig.dispatchers = StateTestDispatchers(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        RibCoroutinesConfig.reset()
    }

    @Test
    fun screenIsUpWhileTheInteractorListensForActions() {
        val shellView = SlotChannelView<PanelState, PanelAction, PanelSlot>(channel, "Panel", PanelState.serializer(), PanelAction.serializer())
        val root = PanelRouter(PanelInteractor(shellView), shellView)
        val counterView = StateChannelView(channel, "Counter", TallyState.serializer(), TallyAction.serializer())
        val counter = TallyRouter(TallyInteractor(counterView), counterView)

        root.launch(ChannelViewHost)
        root.attach(counter, PanelSlot.main)

        assertEquals(
            listOf(
                ChannelMessage.Mount("1", "Panel"),
                render("1", PanelState.serializer(), PanelState(title = "panel")),
                ChannelMessage.Mount("2", "Counter", parentId = "1", slot = "main"),
                render("2", TallyState.serializer(), TallyState(0)),
            ),
            sent,
        )
    }

    @Test
    fun actionsGoStraightToTheInteractor() {
        val view = StateChannelView(channel, "Counter", TallyState.serializer(), TallyAction.serializer())
        val interactor = TallyInteractor(view)
        TallyRouter(interactor, view).mount(ChannelViewHost)
        sent.clear()

        channel.receive("""{"v":1,"op":"action","screenId":"1","action":{"kind":"add","amount":3}}""")

        assertEquals(3, interactor.count)
        assertEquals(listOf(render("1", TallyState.serializer(), TallyState(3))), sent)
    }

    @Test
    fun detachingStopsActionsAndHidingClosesTheChild() {
        val shellView = SlotChannelView<PanelState, PanelAction, PanelSlot>(channel, "Panel", PanelState.serializer(), PanelAction.serializer())
        val root = PanelRouter(PanelInteractor(shellView), shellView)
        val counterView = StateChannelView(channel, "Counter", TallyState.serializer(), TallyAction.serializer())
        val counter = TallyRouter(TallyInteractor(counterView), counterView)
        root.launch(ChannelViewHost)
        root.attach(counter, PanelSlot.side)
        sent.clear()

        root.detach(counter)

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount("2")), sent)
        assertEquals(null, counterView.actions)
    }

    private fun <T> render(screenId: String, serializer: kotlinx.serialization.KSerializer<T>, state: T): ChannelMessage =
        ChannelMessage.Render(screenId, Wire.encodeToJsonElement(serializer, state))
}

// --- 계약은 typealias다(ADR-0027). 화면별 채널 뷰 클래스가 없다 ---

@Serializable
private data class PanelState(val title: String)

@Serializable
private sealed interface PanelAction {
    @Serializable
    data object Close : PanelAction
}

@Suppress("EnumEntryName")
private enum class PanelSlot { main, side }

private typealias PanelViewContract = SlotView<PanelState, PanelAction, PanelSlot>

@Serializable
private data class TallyState(val count: Int)

@Serializable
private sealed interface TallyAction {
    @Serializable
    data class Add(val amount: Int) : TallyAction
}

private typealias TallyViewContract = StateView<TallyState, TallyAction>

private class PanelInteractor(presenter: PanelViewContract) : PresentableInteractor<PanelViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener { }
        presenter.render(PanelState(title = "panel"))
    }

    override fun willResignActive() {
        presenter.actions = null
    }
}

private class PanelRouter(interactor: PanelInteractor, view: PanelViewContract) :
    LaunchRouter<PanelInteractor, PanelViewContract>(interactor, view) {
    fun attach(child: TallyRouter, slot: PanelSlot) {
        attachChild(child)
        viewController.show(child.viewControllable, slot)
    }

    fun detach(child: TallyRouter) {
        detachChild(child)
        viewController.hide(child.viewControllable)
    }
}

private class TallyInteractor(presenter: TallyViewContract) : PresentableInteractor<TallyViewContract>(presenter) {
    var count = 0

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        presenter.render(TallyState(count))
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: TallyAction) {
        when (action) {
            is TallyAction.Add -> count += action.amount
        }
        presenter.render(TallyState(count))
    }
}

private class TallyRouter(interactor: TallyInteractor, view: TallyViewContract) :
    ViewableRouter<TallyInteractor, TallyViewContract>(interactor, view)

private class StateTestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
