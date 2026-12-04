package com.carti.ribs.channel

import com.carti.ribs.Interactor
import com.carti.ribs.LaunchRouter
import com.carti.ribs.Presentable
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewableRouter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.serialization.Serializable
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** RIB 뷰 계약을 채널 화면으로 구현하기(ADR-0026). 인터랙터 활성 → 화면 활성, 라우터 attach/detach → 배치. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChannelViewTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }

    @BeforeTest
    fun setUp() {
        RibCoroutinesConfig.dispatchers = SingleDispatcher(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        RibCoroutinesConfig.reset()
    }

    @Test
    fun rootViewMountsWhenLaunchedAndChildMountsWhenAttachedAndActive() {
        val root = RootRouter(Interactor(), RootChannelView(channel))
        val counterView = CounterChannelView(channel)
        val counter = CounterRouter(CounterInteractor(counterView), counterView)

        root.launch(ChannelViewHost)
        root.attachCounter(counter)

        assertEquals(
            listOf(
                ChannelMessage.Mount("1", "Root"),
                ChannelMessage.Mount("2", "Counter", parentId = "1", slot = "main"),
                render("2", count = 0),
            ),
            sent,
        )
    }

    @Test
    fun actionFromTheShellReachesTheInteractorThroughTheListener() {
        val root = RootRouter(Interactor(), RootChannelView(channel))
        val counterView = CounterChannelView(channel)
        val interactor = CounterInteractor(counterView)
        root.launch(ChannelViewHost)
        root.attachCounter(CounterRouter(interactor, counterView))
        sent.clear()

        channel.receive("""{"v":1,"op":"action","screenId":"2","action":{"kind":"increment"}}""")

        assertEquals(1, interactor.count)
        assertEquals(listOf(render("2", count = 1)), sent)
    }

    @Test
    fun detachingTheChildUnmountsAndClosesItsScreen() {
        val root = RootRouter(Interactor(), RootChannelView(channel))
        val counterView = CounterChannelView(channel)
        val counter = CounterRouter(CounterInteractor(counterView), counterView)
        root.launch(ChannelViewHost)
        root.attachCounter(counter)
        sent.clear()

        root.detachCounter(counter)
        channel.receive("""{"v":1,"op":"action","screenId":"2","action":{"kind":"increment"}}""")

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount("2")), sent)
        assertFailsWith<IllegalStateException> { root.attachCounter(counter) }
    }

    @Test
    fun shuttingDownTheTreeUnmountsChildrenFirst() {
        val root = RootRouter(Interactor(), RootChannelView(channel))
        val counterView = CounterChannelView(channel)
        root.launch(ChannelViewHost)
        root.attachCounter(CounterRouter(CounterInteractor(counterView), counterView))
        sent.clear()

        root.shutdown()

        assertTrue(sent.containsAll(listOf(ChannelMessage.Unmount("2"), ChannelMessage.Unmount("1"))))
        assertEquals(ChannelMessage.Unmount("2"), sent.first())
    }

    @Test
    fun onlyChannelViewsCanBePlaced() {
        assertFailsWith<IllegalArgumentException> { ChannelViewHost.show(object : ViewControllable {}) }
    }

    @Test
    fun hidingAViewClosesTheChildViewsItShowed() {
        val root = RootChannelView(channel)
        ChannelViewHost.show(root)
        val container = ContainerChannelView(channel, "Container")
        val counter = activeCounter()
        root.showMain(container)
        container.showMain(counter)
        sent.clear()

        root.hideMain(container)

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount(counter.screen.screenId), ChannelMessage.Unmount(container.screen.screenId)), sent)
        assertFailsWith<IllegalStateException>("the child view was closed with its parent") { counter.render(CounterViewState(1)) }
    }

    @Test
    fun aChildMovedToAnotherParentIsNotClosedWithTheOldOne() {
        val root = RootChannelView(channel)
        ChannelViewHost.show(root)
        val old = ContainerChannelView(channel, "Old")
        val new = ContainerChannelView(channel, "New")
        val counter = activeCounter()
        root.showMain(old)
        old.showMain(counter)
        new.showMain(counter)

        root.hideMain(old)

        counter.render(CounterViewState(2))
        assertTrue(ChannelMessage.Unmount(counter.screen.screenId) in sent, "moved away from the old parent")
    }

    private fun activeCounter(): CounterChannelView = CounterChannelView(channel).apply {
        listener = object : CounterPresentableListener {
            override fun didTapIncrement() = Unit
        }
    }

    private fun render(screenId: String, count: Int): ChannelMessage =
        ChannelMessage.Render(screenId, Wire.encodeToJsonElement(CounterViewState.serializer(), CounterViewState(count)))
}

// --- 테스트용 RIB 두 개: 리스너 없는 Root(슬롯 main)와 리스너 있는 Counter ---

private interface RootViewControllable : ViewControllable {
    fun showMain(child: ViewControllable)

    fun hideMain(child: ViewControllable)
}

@Serializable
private data class RootViewState(val title: String = "")

@Serializable
private sealed interface RootViewAction

private class RootChannelView(channel: WireChannel) :
    ChannelView<RootViewState, RootViewAction>(channel, "Root", RootViewState.serializer(), RootViewAction.serializer()),
    RootViewControllable {
    init {
        setActive(true)
    }

    override fun onAction(action: RootViewAction) = Unit

    override fun showMain(child: ViewControllable) = showChild(child, "main")

    override fun hideMain(child: ViewControllable) = hideChild(child)
}

private class RootRouter(interactor: Interactor, view: RootViewControllable) : LaunchRouter<Interactor, RootViewControllable>(interactor, view) {
    fun attachCounter(child: CounterRouter) {
        attachChild(child)
        viewController.showMain(child.viewControllable)
    }

    fun detachCounter(child: CounterRouter) {
        detachChild(child)
        viewController.hideMain(child.viewControllable)
    }
}

@Serializable
private data class CounterViewState(val count: Int)

@Serializable
private sealed interface CounterViewAction {
    @Serializable
    data object Increment : CounterViewAction
}

private interface CounterPresentableListener {
    fun didTapIncrement()
}

private interface CounterPresentable : Presentable {
    var listener: CounterPresentableListener?

    fun render(state: CounterViewState)
}

private class CounterChannelView(channel: WireChannel) :
    ChannelView<CounterViewState, CounterViewAction>(channel, "Counter", CounterViewState.serializer(), CounterViewAction.serializer()),
    CounterPresentable {
    override var listener: CounterPresentableListener? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun render(state: CounterViewState) = renderState(state)

    override fun onAction(action: CounterViewAction) {
        when (action) {
            CounterViewAction.Increment -> listener?.didTapIncrement()
        }
    }
}

private class CounterInteractor(presenter: CounterPresentable) :
    PresentableInteractor<CounterPresentable>(presenter), CounterPresentableListener {
    var count = 0

    override fun didBecomeActive() {
        presenter.listener = this
        presenter.render(CounterViewState(count))
    }

    override fun willResignActive() {
        presenter.listener = null
    }

    override fun didTapIncrement() {
        count += 1
        presenter.render(CounterViewState(count))
    }
}

private class CounterRouter(interactor: CounterInteractor, view: CounterChannelView) :
    ViewableRouter<CounterInteractor, ViewControllable>(interactor, view)

/** 모든 RIB 디스패처를 테스트 디스패처 하나로 바꾼다. */
private class SingleDispatcher(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}

/** 자식 하나를 `main` 슬롯에 두는 중간 화면. 리스너가 없어 처음부터 활성이다. */
private class ContainerChannelView(channel: WireChannel, feature: String) :
    ChannelView<RootViewState, RootViewAction>(channel, feature, RootViewState.serializer(), RootViewAction.serializer()) {
    init {
        setActive(true)
    }

    override fun onAction(action: RootViewAction) = Unit

    fun showMain(child: ViewControllable) = showChild(child, "main")
}
