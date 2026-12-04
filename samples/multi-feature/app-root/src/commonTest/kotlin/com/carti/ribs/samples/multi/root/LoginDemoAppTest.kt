package com.carti.ribs.samples.multi.root

import com.carti.ribs.ActionListener
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 로그인 피처만 띄우는 데모 진입점. 부모 대신 사건을 기록한다. */
class LoginDemoAppTest {
    private val view = DemoLoginView()
    private val events = mutableListOf<String>()
    private val root = DemoRootView()
    private lateinit var app: LoginDemoApp

    @BeforeTest
    fun setUp() {
        RibCoroutinesConfig.dispatchers = DemoDispatchers(StandardTestDispatcher())
        app = LoginDemoApp(
            dependency = object : LoginDemoDependency {
                override fun makeRootView(): RootViewContract = root
                override fun makeLoginView(): LoginViewContract = view
            },
            onEvent = { events += it },
        )
        app.start(
            object : ViewHost<RootViewContract> {
                override fun show(view: RootViewContract) {}
                override fun hide(view: RootViewContract) {}
            },
        )
    }

    @AfterTest
    fun tearDown() {
        app.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun showsLoginAndReportsEvents() {
        assertEquals(view, root.shown)
        val actions = assertNotNull(view.actions)

        actions.onAction(LoginViewAction.LoginTapped("kim"))
        actions.onAction(LoginViewAction.SignupTapped)

        assertEquals(listOf("didLogin(kim)", "didRequestSignup"), events)
    }

    @Test
    fun stopDetachesLogin() {
        app.stop()

        assertNull(view.actions)
    }
}

private class DemoRootView : RootViewContract {
    override var actions: ActionListener<RootViewAction>? = null
    var shown: ViewControllable? = null
    override fun render(state: RootViewState) {}

    override fun show(child: ViewControllable, slot: RootSlot) {
        shown = child
    }

    override fun hide(child: ViewControllable) {
        if (shown === child) shown = null
    }
}

private class DemoLoginView : LoginViewContract {
    override var actions: ActionListener<LoginViewAction>? = null
    override fun render(state: LoginViewState) {}
}

private class DemoDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
