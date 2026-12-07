package com.carti.ribs.samples.multi.root

import com.carti.ribs.ActionListener
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewState
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.SignupViewState
import com.carti.ribs.samples.multi.todo.TodoItem
import com.carti.ribs.samples.multi.todo.data.TodoDto
import com.carti.ribs.samples.multi.todo.data.TodoRemoteDataSource
import com.carti.ribs.samples.multi.todo.data.TodoRemoteException
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.TodoViewState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 피처 4개를 루트가 조립한 실제 트리를 가짜 뷰로 돌려 화면 흐름을 확인한다. */
class MultiFeatureAppTest {
    private lateinit var dispatcher: TestDispatcher
    private lateinit var views: FakeViews
    private lateinit var repository: FakeTodoRemote
    private lateinit var app: MultiFeatureApp

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = SingleDispatcher(dispatcher)
        views = FakeViews()
        repository = FakeTodoRemote()
        app = MultiFeatureApp(views, repository)
        app.start(views.host)
        dispatcher.scheduler.advanceUntilIdle()
    }

    @AfterTest
    fun tearDown() {
        app.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun startShowsLogin() {
        assertIs<FakeLoginView>(views.root.current)
    }

    @Test
    fun blankNameShowsErrorAndStaysOnLogin() {
        val login = views.root.current as FakeLoginView

        login.actions!!.onAction(LoginViewAction.LoginTapped("  "))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(EMPTY_NAME_ERROR, login.state.errorMessage)
        assertIs<FakeLoginView>(views.root.current)
    }

    @Test
    fun loginShowsTodoWithTrimmedName() {
        login("  kim ")

        val todo = assertIs<FakeTodoView>(views.root.current)
        assertEquals("kim", todo.state!!.userName)
        assertTrue(todo.state!!.items.isNotEmpty())
        assertTrue(todo.state!!.items.none { it.isDone })
    }

    @Test
    fun toggleMarksItemDone() {
        val todo = login("kim")
        val id = todo.state!!.items.first().id

        todo.actions!!.onAction(TodoViewAction.ToggleTapped(id))
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(todo.state!!.items.first { it.id == id }.isDone)
    }

    @Test
    fun signupCancelReturnsToLogin() {
        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.SignupTapped)
        dispatcher.scheduler.advanceUntilIdle()
        val signup = assertIs<FakeSignupView>(views.root.current)

        signup.actions!!.onAction(SignupViewAction.CancelTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertIs<FakeLoginView>(views.root.current)
        assertEquals(1, views.root.screens.size)
    }

    @Test
    fun signupWithNameShowsTodo() {
        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.SignupTapped)
        dispatcher.scheduler.advanceUntilIdle()
        val signup = views.root.current as FakeSignupView

        signup.actions!!.onAction(SignupViewAction.SignupTapped("lee"))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals("lee", assertIs<FakeTodoView>(views.root.current).state!!.userName)
    }

    @Test
    fun signupBlankNameShowsError() {
        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.SignupTapped)
        dispatcher.scheduler.advanceUntilIdle()
        val signup = views.root.current as FakeSignupView

        signup.actions!!.onAction(SignupViewAction.SignupTapped(""))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(EMPTY_NAME_ERROR, signup.state.errorMessage)
        assertIs<FakeSignupView>(views.root.current)
    }

    @Test
    fun settingsCoversTodoAndCloseKeepsTodoState() {
        val todo = login("kim")
        val id = todo.state!!.items.first().id
        todo.actions!!.onAction(TodoViewAction.ToggleTapped(id))
        dispatcher.scheduler.advanceUntilIdle()

        todo.actions!!.onAction(TodoViewAction.SettingsTapped)
        dispatcher.scheduler.advanceUntilIdle()
        val settings = assertIs<FakeSettingsView>(views.root.current)
        assertEquals("kim", settings.state!!.userName)
        assertFalse(todo in views.root.screens)

        settings.actions!!.onAction(SettingsViewAction.CloseTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(todo, views.root.current)
        assertTrue(todo.state!!.items.first { it.id == id }.isDone)
    }

    @Test
    fun backPressClosesSettingsThenFallsThrough() {
        val todo = login("kim")
        todo.actions!!.onAction(TodoViewAction.SettingsTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(app.handleBackPress())
        assertEquals(todo, views.root.current)
        assertFalse(app.handleBackPress())
    }

    @Test
    fun backPressCancelsSignup() {
        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.SignupTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(app.handleBackPress())
        assertIs<FakeLoginView>(views.root.current)
    }

    @Test
    fun logoutReturnsToLoginAndClearsScreens() {
        val todo = login("kim")
        todo.actions!!.onAction(TodoViewAction.SettingsTapped)
        dispatcher.scheduler.advanceUntilIdle()
        val settings = views.root.current as FakeSettingsView

        settings.actions!!.onAction(SettingsViewAction.LogoutTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertIs<FakeLoginView>(views.root.current)
        assertEquals(1, views.root.screens.size)
        assertNull(todo.actions)
        assertNull(settings.actions)
    }

    @Test
    fun todoShowsLoadingUntilRepositoryAnswers() {
        repository.gate = CompletableDeferred()
        val todo = login("kim")

        assertTrue(todo.state!!.isLoading)
        assertTrue(todo.state!!.items.isEmpty())

        repository.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(todo.state!!.isLoading)
        assertNull(todo.state!!.errorMessage)
        assertEquals(FakeTodoRemote.ITEMS, todo.state!!.items.toList())
        assertEquals(1, repository.calls)
    }

    @Test
    fun loadFailureShowsErrorAndRetryLoads() {
        repository.failuresLeft = 1
        val todo = login("kim")

        assertFalse(todo.state!!.isLoading)
        assertEquals(LOAD_ERROR, todo.state!!.errorMessage)
        assertTrue(todo.state!!.items.isEmpty())

        todo.actions!!.onAction(TodoViewAction.RetryTapped)
        assertTrue(todo.state!!.isLoading)
        assertNull(todo.state!!.errorMessage)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(FakeTodoRemote.ITEMS, todo.state!!.items.toList())
        assertEquals(2, repository.calls)
    }

    @Test
    fun copyResultIsShownAsNoticeAndClearedByNextAction() {
        val todo = login("kim")

        todo.actions!!.onAction(TodoViewAction.ListCopied(succeeded = true))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(COPIED, todo.state!!.notice)

        todo.actions!!.onAction(TodoViewAction.ListCopied(succeeded = false))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(COPY_FAILED, todo.state!!.notice)

        todo.actions!!.onAction(TodoViewAction.ToggleTapped(todo.state!!.items.first().id))
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(todo.state!!.notice)
    }

    @Test
    fun receivedFileAddsTrimmedNonBlankLinesAfterExistingItems() {
        val todo = login("kim")

        todo.actions!!.onAction(TodoViewAction.FileReceived("할일.txt", "  빨래 \r\n\n\t청소\n   \n"))
        dispatcher.scheduler.advanceUntilIdle()

        val items = todo.state!!.items.toList()
        assertEquals(listOf("우유 사기", "운동하기", "빨래", "청소"), items.map { it.title })
        assertEquals(listOf(1, 2, 3, 4), items.map { it.id })
        assertTrue(items.drop(2).none { it.isDone })
        assertEquals("할일.txt에서 2개를 더했습니다", todo.state!!.notice)
    }

    @Test
    fun receivedFileAddsAtMostLimitAndReportsSkippedLines() {
        val todo = login("kim")
        val lines = (1..105).joinToString("\n") { "항목 $it" }

        todo.actions!!.onAction(TodoViewAction.FileReceived("많음.txt", lines))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(2 + 100, todo.state!!.items.size)
        assertEquals("항목 100", todo.state!!.items.last().title)
        assertEquals("많음.txt에서 100개를 더했습니다. 5줄은 한 번에 더할 수 있는 수를 넘어 건너뛰었습니다", todo.state!!.notice)
    }

    @Test
    fun receivedFileWithoutLinesReportsNothingAdded() {
        val todo = login("kim")

        todo.actions!!.onAction(TodoViewAction.FileReceived("빈.txt", " \n\n"))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, todo.state!!.items.size)
        assertEquals("빈.txt에 더할 줄이 없습니다", todo.state!!.notice)
    }

    @Test
    fun receivedFileBeforeListLoadsIsNotAdded() {
        repository.gate = CompletableDeferred()
        val todo = login("kim")

        todo.actions!!.onAction(TodoViewAction.FileReceived("할일.txt", "빨래"))
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(todo.state!!.items.isEmpty())
        assertEquals("목록을 불러온 뒤에 파일을 더하세요", todo.state!!.notice)
        repository.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(FakeTodoRemote.ITEMS, todo.state!!.items.toList())
    }

    @Test
    fun unauthorizedReturnsToLoginWithoutShowingError() {
        repository.failure = TodoRemoteException.Unauthorized("가짜 401")
        repository.gate = CompletableDeferred()
        val todo = login("kim")

        repository.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()

        assertIs<FakeLoginView>(views.root.current)
        assertEquals(1, views.root.screens.size)
        assertNull(todo.actions)
        assertFalse(todo.state!!.isLoading)
        assertNull(todo.state!!.errorMessage)
    }

    @Test
    fun retryWhileLoadingDoesNotStartSecondRequest() {
        repository.gate = CompletableDeferred()
        val todo = login("kim")

        todo.actions!!.onAction(TodoViewAction.RetryTapped)
        dispatcher.scheduler.advanceUntilIdle()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, repository.calls)
    }

    @Test
    fun logoutWhileLoadingCancelsRequest() {
        repository.gate = CompletableDeferred()
        val todo = login("kim")
        todo.actions!!.onAction(TodoViewAction.SettingsTapped)
        dispatcher.scheduler.advanceUntilIdle()

        (views.root.current as FakeSettingsView).actions!!.onAction(SettingsViewAction.LogoutTapped)
        dispatcher.scheduler.advanceUntilIdle()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(repository.cancelled)
        assertTrue(todo.state!!.isLoading)
    }

    @Test
    fun settingsCloseDoesNotReloadTodos() {
        val todo = login("kim")
        todo.actions!!.onAction(TodoViewAction.SettingsTapped)
        dispatcher.scheduler.advanceUntilIdle()
        (views.root.current as FakeSettingsView).actions!!.onAction(SettingsViewAction.CloseTapped)
        dispatcher.scheduler.advanceUntilIdle()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, repository.calls)
    }

    @Test
    fun stopDetachesTree() {
        val login = views.root.current as FakeLoginView
        assertNotNull(login.actions)

        app.stop()

        assertNull(login.actions)
        assertNull(views.host.shown)
    }

    private fun login(name: String): FakeTodoView {
        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.LoginTapped(name))
        dispatcher.scheduler.advanceUntilIdle()
        return views.root.current as FakeTodoView
    }

    private companion object {
        const val EMPTY_NAME_ERROR = "이름을 입력하세요"
        const val LOAD_ERROR = "할 일 목록을 불러오지 못했습니다"
        const val COPIED = "목록을 복사했습니다"
        const val COPY_FAILED = "목록을 복사하지 못했습니다"
    }
}

/** [gate]가 있으면 완료될 때까지 기다린다. [failuresLeft]번은 실패한다. */
internal class FakeTodoRemote : TodoRemoteDataSource {
    var gate: CompletableDeferred<Unit>? = null
    var failuresLeft = 0
    /** 있으면 매번 이것을 던진다. */
    var failure: TodoRemoteException? = null
    var calls = 0
    var cancelled = false

    override suspend fun fetchTodos(): List<TodoDto> {
        calls++
        try {
            gate?.await()
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        }
        failure?.let { throw it }
        if (failuresLeft > 0) {
            failuresLeft--
            throw TodoRemoteException.Failed("가짜 실패")
        }
        return ITEMS.map { TodoDto(it.id, it.title, it.isDone) }
    }

    companion object {
        val ITEMS = listOf(TodoItem(1, "우유 사기", false), TodoItem(2, "운동하기", false))
    }
}

internal class FakeViews : RootDependency {
    val root = FakeRootView()
    val host = FakeHost()
    override fun makeRootView(): RootViewContract = root
    override fun makeLoginView(): LoginViewContract = FakeLoginView()
    override fun makeSignupView(): SignupViewContract = FakeSignupView()
    override fun makeTodoView(): TodoViewContract = FakeTodoView()
    override fun makeSettingsView(): SettingsViewContract = FakeSettingsView()
}

internal class FakeHost : ViewHost<RootViewContract> {
    var shown: RootViewContract? = null
    override fun show(view: RootViewContract) {
        shown = view
    }

    override fun hide(view: RootViewContract) {
        if (shown === view) shown = null
    }
}

/** 슬롯마다 화면 하나를 두고, overlay가 있으면 그것을, 없으면 main을 현재 화면으로 본다(플랫폼 뷰와 같은 모습). */
internal class FakeRootView : RootViewContract {
    override var actions: ActionListener<RootViewAction>? = null
    var state: RootViewState? = null
    private val slots = mutableMapOf<RootSlot, ViewControllable>()
    val current: ViewControllable? get() = slots[RootSlot.overlay] ?: slots[RootSlot.main]

    /** 지금 보이는 화면. */
    val screens: List<ViewControllable> get() = listOfNotNull(current)

    override fun render(state: RootViewState) {
        this.state = state
    }

    override fun show(child: ViewControllable, slot: RootSlot) {
        slots[slot] = child
    }

    override fun hide(child: ViewControllable) {
        slots.entries.removeAll { it.value === child }
    }
}

internal class FakeLoginView : LoginViewContract {
    override var actions: ActionListener<LoginViewAction>? = null
    var state = LoginViewState()
    override fun render(state: LoginViewState) {
        this.state = state
    }
}

internal class FakeSignupView : SignupViewContract {
    override var actions: ActionListener<SignupViewAction>? = null
    var state = SignupViewState()
    override fun render(state: SignupViewState) {
        this.state = state
    }
}

internal class FakeTodoView : TodoViewContract {
    override var actions: ActionListener<TodoViewAction>? = null
    var state: TodoViewState? = null
    override fun render(state: TodoViewState) {
        this.state = state
    }
}

internal class FakeSettingsView : SettingsViewContract {
    override var actions: ActionListener<SettingsViewAction>? = null
    var state: SettingsViewState? = null
    override fun render(state: SettingsViewState) {
        this.state = state
    }
}

/** 피처가 코루틴을 쓰지 않아도 활성 구간 스코프가 메인 디스패처를 만들므로 테스트 디스패처를 넣는다. */
internal class SingleDispatcher(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
