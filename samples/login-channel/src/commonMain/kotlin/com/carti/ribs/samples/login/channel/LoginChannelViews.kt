package com.carti.ribs.samples.login.channel

import com.carti.ribs.ViewControllable
import com.carti.ribs.channel.ChannelView
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.samples.login.LoggedInPresentableListener
import com.carti.ribs.samples.login.LoggedInViewContract
import com.carti.ribs.samples.login.LoggedOutPresentableListener
import com.carti.ribs.samples.login.LoggedOutViewContract
import com.carti.ribs.samples.login.RootViewControllable
import com.carti.ribs.samples.login.Todo
import com.carti.ribs.samples.login.TodoDetailPresentableListener
import com.carti.ribs.samples.login.TodoDetailViewContract
import com.carti.ribs.samples.login.TodoListPresentableListener
import com.carti.ribs.samples.login.TodoListViewContract
import com.carti.ribs.samples.login.LoggedInViewState as LoggedInContractState
import com.carti.ribs.samples.login.LoggedOutViewState as LoggedOutContractState

// login-shared 뷰 계약을 채널 화면으로 구현한다(ADR-0026). 리스너가 붙어 있는 동안(인터랙터 활성) 화면이 올라간다.

/** 루트. 자식 하나를 `content` 슬롯에 둔다. 리스너가 없어 처음부터 활성이다. 셸의 뒤로 가기는 [onBackPressed]로 넘긴다. */
internal class RootChannelView(channel: WireChannel, private val onBackPressed: () -> Boolean) :
    ChannelView<RootViewState, RootViewAction>(channel, "Root", RootViewState.serializer(), RootViewAction.serializer()),
    RootViewControllable {
    init {
        setActive(true)
        renderState(RootViewState())
    }

    override fun showScreen(screen: ViewControllable) = showChild(screen, "content")

    override fun hideScreen(screen: ViewControllable) = hideChild(screen)

    override fun onAction(action: RootViewAction) {
        when (action) {
            RootViewAction.BackPressed -> onBackPressed()
        }
    }
}

internal class LoggedOutChannelView(channel: WireChannel) :
    ChannelView<LoggedOutViewState, LoggedOutViewAction>(channel, "LoggedOut", LoggedOutViewState.serializer(), LoggedOutViewAction.serializer()),
    LoggedOutViewContract {
    init {
        // 인터랙터는 첫 render를 하지 않는다(플랫폼 뷰는 기본 상태로 그린다). 셸은 첫 render 전에는 그리지 않으므로 기본 상태를 먼저 보낸다.
        render(LoggedOutContractState())
    }

    override var listener: LoggedOutPresentableListener? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun render(state: LoggedOutContractState) = renderState(LoggedOutViewState(state.isLoading, state.errorMessage))

    override fun onAction(action: LoggedOutViewAction) {
        when (action) {
            is LoggedOutViewAction.LoginTapped -> listener?.didTapLogin(action.rawName)
        }
    }
}

/** 로그인한 화면. 목록은 `list`, 상세는 `detail` 슬롯에 둔다. 상세를 목록 위에 겹칠지는 셸 뷰가 정한다. */
internal class LoggedInChannelView(channel: WireChannel) :
    ChannelView<LoggedInViewState, LoggedInViewAction>(channel, "LoggedIn", LoggedInViewState.serializer(), LoggedInViewAction.serializer()),
    LoggedInViewContract {
    override var listener: LoggedInPresentableListener? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun render(state: LoggedInContractState) = renderState(LoggedInViewState(state.userName, state.sessionSeconds))

    override fun showScreen(screen: ViewControllable) = showChild(screen, slotOf(screen))

    override fun hideScreen(screen: ViewControllable) = hideChild(screen)

    override fun onAction(action: LoggedInViewAction) {
        when (action) {
            LoggedInViewAction.LogoutTapped -> listener?.didTapLogout()
        }
    }

    private fun slotOf(screen: ViewControllable): String = when (screen) {
        is TodoListChannelView -> "list"
        is TodoDetailChannelView -> "detail"
        else -> throw IllegalArgumentException("LoggedIn has no slot for ${screen::class.simpleName}")
    }
}

internal class TodoListChannelView(channel: WireChannel) :
    ChannelView<TodoListViewState, TodoListViewAction>(channel, "TodoList", TodoListViewState.serializer(), TodoListViewAction.serializer()),
    TodoListViewContract {
    override var listener: TodoListPresentableListener? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun showTodos(todos: List<Todo>) = renderState(TodoListViewState(todos.map { TodoItem(it.id, it.title, it.isDone) }))

    override fun onAction(action: TodoListViewAction) {
        when (action) {
            is TodoListViewAction.TodoTapped -> listener?.didTapTodo(action.id)
        }
    }
}

internal class TodoDetailChannelView(channel: WireChannel) :
    ChannelView<TodoDetailViewState, TodoDetailViewAction>(channel, "TodoDetail", TodoDetailViewState.serializer(), TodoDetailViewAction.serializer()),
    TodoDetailViewContract {
    override var listener: TodoDetailPresentableListener? = null
        set(value) {
            field = value
            setActive(value != null)
        }

    override fun showTodo(title: String, isDone: Boolean) = renderState(TodoDetailViewState(title, isDone))

    override fun onAction(action: TodoDetailViewAction) {
        when (action) {
            TodoDetailViewAction.ToggleDoneTapped -> listener?.didTapToggleDone()
            TodoDetailViewAction.BackTapped -> listener?.didTapBack()
        }
    }
}
