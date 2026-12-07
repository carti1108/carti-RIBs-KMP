package com.carti.ribs.samples.multi.todo

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.samples.multi.auth.testing.StubObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.todo.domain.AddTodosResult
import com.carti.ribs.samples.multi.todo.domain.TodoException
import com.carti.ribs.samples.multi.todo.testing.FakeTodoView
import com.carti.ribs.samples.multi.todo.testing.SpyAddTodosUseCase
import com.carti.ribs.samples.multi.todo.testing.SpyLoadTodosUseCase
import com.carti.ribs.samples.multi.todo.testing.SpyTodoListener
import com.carti.ribs.samples.multi.todo.testing.SpyToggleTodoUseCase
import com.carti.ribs.samples.multi.todo.testing.StubObserveTodosUseCase
import com.carti.ribs.samples.multi.todo.testing.sampleTodos
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TodoInteractorTest {
    private lateinit var dispatcher: TestDispatcher
    private val view = FakeTodoView()
    private val load = SpyLoadTodosUseCase()
    private val observe = StubObserveTodosUseCase()
    private val toggle = SpyToggleTodoUseCase()
    private val add = SpyAddTodosUseCase()
    private val listener = SpyTodoListener()
    private val interactor = TodoInteractor(
        view,
        TodoUseCases(load, observe, toggle, add),
        StubObserveCurrentUserUseCase(),
        listener,
    )

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = TestDispatchers(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        if (interactor.isActive) interactor.deactivate()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun activationLoadsAndShowsLoading() {
        interactor.activate()

        assertTrue(view.state!!.isLoading)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, load.calls)
        assertFalse(view.state!!.isLoading)
    }

    @Test
    fun observedTodosAreRenderedWithUserName() {
        start()

        assertEquals("kim", view.state!!.userName)
        assertEquals(sampleTodos.map { TodoItem(it.id, it.title, it.isDone) }, view.state!!.items.toList())
    }

    @Test
    fun unavailableShowsErrorAndRetryLoadsAgain() {
        load.failure = TodoException.Unavailable("가짜")
        start()
        assertEquals(TodoInteractor.LOAD_ERROR, view.state!!.errorMessage)

        load.failure = null
        view.send(TodoViewAction.RetryTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, load.calls)
        assertNull(view.state!!.errorMessage)
    }

    @Test
    fun unauthorizedAsksParentToSignInWithoutError() {
        load.failure = TodoException.Unauthorized("가짜 401")
        start()

        assertEquals(1, listener.didRequireSignInCalls)
        assertNull(view.state!!.errorMessage)
        assertFalse(view.state!!.isLoading)
    }

    @Test
    fun toggleSendsIdToUseCase() {
        start()

        view.send(TodoViewAction.ToggleTapped(2))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(2), toggle.received)
    }

    @Test
    fun toggleWithUnknownIdFailsAtCallSite() {
        start()

        assertFailsWith<IllegalArgumentException> { view.send(TodoViewAction.ToggleTapped(99)) }
    }

    @Test
    fun receivedFileReportsAddResult() {
        start()
        add.result = AddTodosResult.Added(added = 100, skipped = 5)

        view.send(TodoViewAction.FileReceived("많음.txt", "본문"))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("본문"), add.received)
        assertEquals("많음.txt에서 100개를 더했습니다. 5줄은 한 번에 더할 수 있는 수를 넘어 건너뛰었습니다", view.state!!.notice)
    }

    @Test
    fun receivedFileBeforeLoadIsReported() {
        start()
        add.result = AddTodosResult.NotLoaded

        view.send(TodoViewAction.FileReceived("할일.txt", "빨래"))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(TodoInteractor.NOT_LOADED, view.state!!.notice)
    }

    @Test
    fun noticeIsClearedByNextAction() {
        start()
        view.send(TodoViewAction.ListCopied(succeeded = true))
        assertEquals(TodoInteractor.COPIED, view.state!!.notice)

        view.send(TodoViewAction.ListCopied(succeeded = false))
        assertEquals(TodoInteractor.COPY_FAILED, view.state!!.notice)

        view.send(TodoViewAction.SettingsTapped)
        observe.todos.value = sampleTodos.drop(1)
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(view.state!!.notice)
        assertEquals(1, listener.didRequestSettingsCalls)
    }

    @Test
    fun reactivationDoesNotReloadLoadedList() {
        start()
        interactor.deactivate()

        interactor.activate()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, load.calls)
    }

    /** 목록을 준비하고 활성화한 뒤 끝까지 돌린다. */
    private fun start() {
        observe.todos.value = sampleTodos
        interactor.activate()
        dispatcher.scheduler.advanceUntilIdle()
    }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
