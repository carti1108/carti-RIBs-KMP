package com.carti.ribs.samples.multi.example

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.testing.FakeLoginView
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.testing.FakeSettingsView
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.testing.FakeSignupView
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.testing.FakeTodoView
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class ScreenExampleTest {
    private lateinit var dispatcher: TestDispatcher
    private val views = FakeViews()
    private val hostView = FakeHostView()
    private val host = FakeHost()
    private var example: ScreenExample? = null

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = TestDispatchers(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        example?.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun everyScreenCanBeLaunchedAlone() {
        ExampleScreen.entries.forEach { screen ->
            val launched = ScreenExample(screen, views, hostView)
            launched.start(host)
            dispatcher.scheduler.advanceUntilIdle()

            assertSame(hostView, host.shown)
            assertEquals(views.last, hostView.current, "$screen")

            launched.stop()
            assertNull(hostView.current)
        }
    }

    @Test
    fun loginExampleValidatesNameWithoutLeavingTheScreen() {
        start(ExampleScreen.login)
        val login = assertIs<FakeLoginView>(hostView.current)

        login.send(LoginViewAction.LoginTapped(" "))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("이름을 입력하세요", login.state?.errorMessage)

        login.send(LoginViewAction.LoginTapped("kim"))
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(login.state?.errorMessage)
        assertSame(login, hostView.current)
    }

    @Test
    fun todoExampleShowsSampleTodos() {
        start(ExampleScreen.todo)

        val todo = assertIs<FakeTodoView>(hostView.current)
        assertEquals(listOf("우유 사기", "운동하기", "책 읽기"), todo.state!!.items.map { it.title })
        assertEquals("kim", todo.state!!.userName)
    }

    @Test
    fun settingsExampleShowsSampleUser() {
        start(ExampleScreen.settings)

        assertEquals("kim", assertIs<FakeSettingsView>(hostView.current).state?.userName)
    }

    private fun start(screen: ExampleScreen) {
        example = ScreenExample(screen, views, hostView).also { it.start(host) }
        dispatcher.scheduler.advanceUntilIdle()
    }
}

private class FakeViews : ExampleViewFactory {
    var last: ViewControllable? = null
    override fun makeLoginView(): LoginViewContract = FakeLoginView().also { last = it }
    override fun makeSignupView(): SignupViewContract = FakeSignupView().also { last = it }
    override fun makeTodoView(): TodoViewContract = FakeTodoView().also { last = it }
    override fun makeSettingsView(): SettingsViewContract = FakeSettingsView().also { last = it }
}

private class FakeHostView : ExampleHostView {
    var current: ViewControllable? = null
    override fun show(child: ViewControllable) {
        current = child
    }

    override fun hide(child: ViewControllable) {
        if (current === child) current = null
    }
}

private class FakeHost : ViewHost<ExampleHostView> {
    var shown: ExampleHostView? = null
    override fun show(view: ExampleHostView) {
        shown = view
    }

    override fun hide(view: ExampleHostView) {
        if (shown === view) shown = null
    }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
