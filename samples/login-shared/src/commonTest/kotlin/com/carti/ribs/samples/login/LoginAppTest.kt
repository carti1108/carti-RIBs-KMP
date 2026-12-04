package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class LoginAppTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var factory: FakeAppComponent
    private lateinit var host: FakeHost
    private lateinit var auth: FakeAuthService
    private lateinit var app: LoginApp

    @BeforeTest
    fun setUp() {
        RibCoroutinesConfig.dispatchers = SingleDispatcher(dispatcher)
        auth = FakeAuthService()
        factory = FakeAppComponent(auth)
        host = FakeHost()
        app = LoginApp(factory)
    }

    @AfterTest
    fun tearDown() {
        app.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun startShowsRootWithLoggedOutScreen() {
        app.start(host)

        assertSame(factory.root, host.shown)
        assertSame(loggedOut(), factory.root.screen)
    }

    @Test
    fun blankNameShowsErrorWithoutCallingService() = appTest {
        app.start(host)

        loggedOut().actions?.onAction(LoggedOutViewAction.LoginTapped("   "))
        runCurrent()

        assertEquals(LoggedOutInteractor.EMPTY_NAME_ERROR, loggedOut().error)
        assertEquals(emptyList(), auth.requests)
    }

    @Test
    fun loginShowsLoadingUntilServiceResponds() = appTest {
        app.start(host)

        loggedOut().actions?.onAction(LoggedOutViewAction.LoginTapped("  carti "))
        runCurrent()

        assertEquals(listOf("carti"), auth.requests)
        assertTrue(loggedOut().isLoading)
        assertSame(loggedOut(), factory.root.screen)
    }

    @Test
    fun successfulLoginSwitchesToLoggedIn() = appTest {
        app.start(host)
        login("carti")

        auth.respond(AuthResult.Success("carti"))
        runCurrent()

        assertSame(factory.loggedIn.last(), factory.root.screen)
        assertEquals("carti", factory.loggedIn.last().userName)
    }

    @Test
    fun failedLoginShowsErrorAndStopsLoading() = appTest {
        app.start(host)
        login("carti")

        auth.respond(AuthResult.Failure("서버 오류"))
        runCurrent()

        assertEquals("서버 오류", loggedOut().error)
        assertFalse(loggedOut().isLoading)
        assertSame(loggedOut(), factory.root.screen)
    }

    @Test
    fun tapWhileLoadingIsIgnored() = appTest {
        app.start(host)
        login("carti")

        loggedOut().actions?.onAction(LoggedOutViewAction.LoginTapped("other"))
        runCurrent()

        assertEquals(listOf("carti"), auth.requests)
    }

    @Test
    fun stopWhileLoadingCancelsRequest() = appTest {
        app.start(host)
        login("carti")

        app.stop()
        runCurrent()

        assertTrue(auth.wasCancelled)
        assertTrue(host.hidden)
    }

    @Test
    fun logoutReturnsToFreshLoggedOutScreen() = appTest {
        app.start(host)
        login("carti")
        auth.respond(AuthResult.Success("carti"))
        runCurrent()

        factory.loggedIn.last().actions?.onAction(LoggedInViewAction.LogoutTapped)

        assertEquals(2, factory.loggedOut.size)
        assertSame(loggedOut(), factory.root.screen)
        assertFalse(loggedOut().isLoading)
        assertNull(factory.loggedIn.last().actions)
    }

    @Test
    fun loggedInShowsTodoListByDefault() = appTest {
        startLoggedIn()

        assertSame(factory.todoLists.last(), factory.loggedIn.last().screen)
        assertEquals(TodoStore.SAMPLE_TODOS, factory.todoLists.last().todos)
    }

    @Test
    fun initialTodosReplaceTheSampleList() = appTest {
        val todos = listOf(Todo(7, "측정용", isDone = false))
        app.stop()
        app = LoginApp(factory, todos)

        startLoggedIn()

        assertEquals(todos, factory.todoLists.last().todos)
    }

    @Test
    fun selectingTodoPushesDetailAndBackPopsIt() = appTest {
        startLoggedIn()

        factory.todoLists.last().actions?.onAction(TodoListViewAction.TodoTapped(2))
        assertSame(factory.todoDetails.last(), factory.loggedIn.last().screen)
        assertEquals("RIB 문서 읽기", factory.todoDetails.last().title)

        assertTrue(app.handleBackPress())
        assertSame(factory.todoLists.last(), factory.loggedIn.last().screen)
        assertNull(factory.todoDetails.last().actions)

        assertFalse(app.handleBackPress())
    }

    @Test
    fun backOnLoggedOutScreenIsNotHandled() {
        app.start(host)

        assertFalse(app.handleBackPress())
    }

    @Test
    fun togglingDoneInDetailUpdatesListThroughSharedStore() = appTest {
        startLoggedIn()
        factory.todoLists.last().actions?.onAction(TodoListViewAction.TodoTapped(1))

        factory.todoDetails.last().actions?.onAction(TodoDetailViewAction.ToggleDoneTapped)
        factory.todoDetails.last().actions?.onAction(TodoDetailViewAction.BackTapped)
        runCurrent()

        assertEquals(true, factory.todoDetails.last().isDone)
        assertEquals(listOf(1L), factory.todoLists.last().todos.filter { it.isDone }.map { it.id })
        assertSame(factory.todoLists.last(), factory.loggedIn.last().screen)
    }

    @Test
    fun sessionTimerTicksWhileLoggedInAndStopsAfterLogout() = appTest {
        startLoggedIn()
        val view = factory.loggedIn.last()
        assertEquals(0, view.sessionSeconds)

        advanceTimeBy(2_500)
        assertEquals(2, view.sessionSeconds)

        view.actions?.onAction(LoggedInViewAction.LogoutTapped)
        advanceTimeBy(5_000)
        assertEquals(2, view.sessionSeconds)
    }

    @Test
    fun savedStateRestoresUserOpenDetailAndDoneTodos() = appTest {
        startLoggedIn()
        factory.todoLists.last().actions?.onAction(TodoListViewAction.TodoTapped(3))
        factory.todoDetails.last().actions?.onAction(TodoDetailViewAction.ToggleDoneTapped)
        val saved = app.saveState()
        app.stop()

        val restoredFactory = FakeAppComponent()
        val restored = LoginApp(restoredFactory)
        restored.start(FakeHost(), saved)
        runCurrent()

        assertTrue(restoredFactory.loggedOut.isEmpty())
        assertEquals("carti", restoredFactory.loggedIn.last().userName)
        assertSame(restoredFactory.todoDetails.last(), restoredFactory.loggedIn.last().screen)
        assertEquals("운동하기", restoredFactory.todoDetails.last().title)
        assertEquals(true, restoredFactory.todoDetails.last().isDone)
        restored.stop()
    }

    /**
     * 로그인하면 세션 타이머가 끝없이 돌기 때문에, runTest가 끝나기 전에 트리를 내려 코루틴을 정리한다.
     * 타임아웃은 그래도 남는 코루틴 때문에 테스트가 멈추지 않게 하는 안전장치다.
     */
    private fun appTest(block: suspend TestScope.() -> Unit) = runTest(dispatcher, timeout = TEST_TIMEOUT) {
        try {
            block()
        } finally {
            app.stop()
        }
    }

    private fun TestScope.startLoggedIn() {
        app.start(host)
        login("carti")
        auth.respond(AuthResult.Success("carti"))
        runCurrent()
    }

    private fun TestScope.login(name: String) {
        loggedOut().actions?.onAction(LoggedOutViewAction.LoginTapped(name))
        runCurrent()
    }

    private fun loggedOut(): FakeLoggedOutView = factory.loggedOut.last()
}

private val TEST_TIMEOUT = 10.seconds

private class SingleDispatcher(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}

/** 응답 시점을 테스트가 정하는 인증 서비스. */
private class FakeAuthService : AuthService {
    val requests = mutableListOf<String>()
    var wasCancelled = false
        private set
    private var pending = CompletableDeferred<AuthResult>()

    override suspend fun signIn(userName: String): AuthResult {
        requests += userName
        pending = CompletableDeferred()
        try {
            return pending.await()
        } catch (e: CancellationException) {
            wasCancelled = true
            throw e
        }
    }

    fun respond(result: AuthResult) {
        pending.complete(result)
    }
}

private class FakeRootView : RootViewContract {
    override var actions: ActionListener<RootViewAction>? = null
    var state: RootViewState? = null
    var screen: ViewControllable? = null
    override fun render(state: RootViewState) { this.state = state }
    override fun show(child: ViewControllable, slot: RootSlot) { screen = child }
    override fun hide(child: ViewControllable) { if (screen === child) screen = null }
}

private class FakeLoggedOutView : LoggedOutViewContract {
    override var actions: ActionListener<LoggedOutViewAction>? = null
    var state: LoggedOutViewState = LoggedOutViewState()
    val error: String? get() = state.errorMessage
    val isLoading: Boolean get() = state.isLoading
    override fun render(state: LoggedOutViewState) { this.state = state }
}

/** 슬롯 두 개를 기억하고, 상세가 열려 있으면 상세를 보인다(플랫폼 뷰와 같은 모습). */
private class FakeLoggedInView : LoggedInViewContract {
    override var actions: ActionListener<LoggedInViewAction>? = null
    var state: LoggedInViewState? = null
    val userName: String? get() = state?.userName
    val sessionSeconds: Int? get() = state?.sessionSeconds
    private val slots = mutableMapOf<LoggedInSlot, ViewControllable>()
    val screen: ViewControllable? get() = slots[LoggedInSlot.detail] ?: slots[LoggedInSlot.list]
    override fun render(state: LoggedInViewState) { this.state = state }
    override fun show(child: ViewControllable, slot: LoggedInSlot) { slots[slot] = child }
    override fun hide(child: ViewControllable) { slots.entries.removeAll { it.value === child } }
}

private class FakeTodoListView : TodoListViewContract {
    override var actions: ActionListener<TodoListViewAction>? = null
    var todos: List<Todo> = emptyList()
    override fun render(state: TodoListViewState) { todos = state.todos }
}

private class FakeTodoDetailView : TodoDetailViewContract {
    override var actions: ActionListener<TodoDetailViewAction>? = null
    var title: String? = null
    var isDone: Boolean? = null
    override fun render(state: TodoDetailViewState) { title = state.title; isDone = state.isDone }
}

private class FakeAppComponent(override val authService: AuthService = FakeAuthService()) : RootDependency {
    val root = FakeRootView()
    val loggedOut = mutableListOf<FakeLoggedOutView>()
    val loggedIn = mutableListOf<FakeLoggedInView>()
    val todoLists = mutableListOf<FakeTodoListView>()
    val todoDetails = mutableListOf<FakeTodoDetailView>()
    override fun makeTodoListView(): TodoListViewContract = FakeTodoListView().also { todoLists += it }
    override fun makeTodoDetailView(): TodoDetailViewContract = FakeTodoDetailView().also { todoDetails += it }
    override fun makeRootView(): RootViewContract = root
    override fun makeLoggedOutView(): LoggedOutViewContract = FakeLoggedOutView().also { loggedOut += it }
    override fun makeLoggedInView(): LoggedInViewContract = FakeLoggedInView().also { loggedIn += it }
}

private class FakeHost : ViewHost<RootViewContract> {
    var shown: RootViewContract? = null
    var hidden = false
    override fun show(view: RootViewContract) { shown = view }
    override fun hide(view: RootViewContract) { hidden = true }
}
