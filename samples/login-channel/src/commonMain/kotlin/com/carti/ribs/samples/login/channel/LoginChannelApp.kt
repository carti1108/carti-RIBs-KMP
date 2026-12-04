package com.carti.ribs.samples.login.channel

import com.carti.ribs.channel.ChannelViewHost
import com.carti.ribs.channel.SlotChannelView
import com.carti.ribs.channel.StateChannelView
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.samples.login.AuthService
import com.carti.ribs.samples.login.DelayedAuthService
import com.carti.ribs.samples.login.LoggedInViewAction
import com.carti.ribs.samples.login.LoggedInViewContract
import com.carti.ribs.samples.login.LoggedInViewState
import com.carti.ribs.samples.login.LoggedOutViewAction
import com.carti.ribs.samples.login.LoggedOutViewContract
import com.carti.ribs.samples.login.LoggedOutViewState
import com.carti.ribs.samples.login.LoginApp
import com.carti.ribs.samples.login.RootDependency
import com.carti.ribs.samples.login.RootViewAction
import com.carti.ribs.samples.login.RootViewContract
import com.carti.ribs.samples.login.RootViewState
import com.carti.ribs.samples.login.Todo
import com.carti.ribs.samples.login.TodoDetailViewAction
import com.carti.ribs.samples.login.TodoDetailViewContract
import com.carti.ribs.samples.login.TodoDetailViewState
import com.carti.ribs.samples.login.TodoListViewAction
import com.carti.ribs.samples.login.TodoListViewContract
import com.carti.ribs.samples.login.TodoListViewState
import com.carti.ribs.samples.login.TodoStore

/**
 * 채널로 그리는 로그인 샘플의 진입점(ADR-0021). 셸은 이 클래스만 본다.
 *
 * - 코어 → 셸: 생성자에 넘긴 [onMessage]가 wire 메시지(JSON 문자열)를 받는다.
 * - 셸 → 코어: [send]로 셸의 메시지를 넘긴다.
 * - [start]·[stop]으로 RIB 트리를 시작하고 끝낸다. [saveState]로 받은 문자열을 다음 [start]에 넘기면 복원한다. 모두 메인 스레드에서 부른다(ADR-0005).
 */
class LoginChannelApp private constructor(authDelayMillis: Long, initialTodos: List<Todo>, onMessage: (String) -> Unit) {
    private val channel = WireChannel(onMessage)
    private val app: LoginApp =
        LoginApp(ChannelRootDependency(channel, DelayedAuthService(authDelayMillis)), initialTodos)

    constructor(authDelayMillis: Long = DEFAULT_AUTH_DELAY_MILLIS, onMessage: (String) -> Unit) :
        this(authDelayMillis, TodoStore.SAMPLE_TODOS, onMessage)

    /**
     * 할 일 목록을 `할 일 1`부터 [todoCount]개로 채운다. render 비용 실측(ADR-0021, `docs/building.md`)에 쓴다.
     * @throws IllegalArgumentException [todoCount]가 1보다 작을 때.
     */
    @Throws(IllegalArgumentException::class)
    constructor(authDelayMillis: Long, todoCount: Int, onMessage: (String) -> Unit) :
        this(authDelayMillis, numberedTodos(todoCount), onMessage)

    /** [savedState]는 이전 실행에서 [saveState]가 돌려준 문자열이다. null이면 처음부터 시작한다(ADR-0008). */
    fun start(savedState: String? = null) {
        app.start(ChannelViewHost, savedState)
    }

    /** 지금 트리의 저장 상태. 셸이 백그라운드로 갈 때 받아 두었다가 다음 [start]에 넘긴다. */
    fun saveState(): String = app.saveState()

    /**
     * 셸에서 온 메시지 하나. [onMessage] 안에서 불러도 된다. 그때 온 액션은 진행 중인 작업이 끝난 뒤 처리한다.
     * @throws IllegalArgumentException 메시지가 wire 규칙에 맞지 않을 때.
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    fun send(message: String) {
        channel.receive(message)
    }

    fun stop() {
        app.stop()
    }

    companion object {
        /** 샘플 로그인 지연. 이름이 `fail`이면 실패한다. */
        const val DEFAULT_AUTH_DELAY_MILLIS: Long = 800

        private fun numberedTodos(count: Int): List<Todo> {
            require(count > 0) { "todoCount must be positive: $count" }
            return List(count) { index -> Todo(index + 1L, "할 일 ${index + 1}", isDone = false) }
        }
    }
}

/** 모든 뷰를 범용 채널 뷰로 만든다(ADR-0027). 화면별 클래스가 없다. */
private class ChannelRootDependency(
    private val channel: WireChannel,
    override val authService: AuthService,
) : RootDependency {
    override fun makeRootView(): RootViewContract =
        SlotChannelView(channel, "Root", RootViewState.serializer(), RootViewAction.serializer())

    override fun makeLoggedOutView(): LoggedOutViewContract =
        StateChannelView(channel, "LoggedOut", LoggedOutViewState.serializer(), LoggedOutViewAction.serializer())

    override fun makeLoggedInView(): LoggedInViewContract =
        SlotChannelView(channel, "LoggedIn", LoggedInViewState.serializer(), LoggedInViewAction.serializer())

    override fun makeTodoListView(): TodoListViewContract =
        StateChannelView(channel, "TodoList", TodoListViewState.serializer(), TodoListViewAction.serializer())

    override fun makeTodoDetailView(): TodoDetailViewContract =
        StateChannelView(channel, "TodoDetail", TodoDetailViewState.serializer(), TodoDetailViewAction.serializer())
}
