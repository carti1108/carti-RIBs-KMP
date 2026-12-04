package com.carti.ribs.samples.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.carti.ribs.ActionListener
import com.carti.ribs.ViewControllable
import com.carti.ribs.compose.ComposeRenderable
import com.carti.ribs.compose.ComposeScreenSlot
import com.carti.ribs.compose.RibSlot
import com.carti.ribs.samples.login.AuthService
import com.carti.ribs.samples.login.LoggedInSlot
import com.carti.ribs.samples.login.LoggedInViewAction
import com.carti.ribs.samples.login.LoggedInViewContract
import com.carti.ribs.samples.login.LoggedInViewState
import com.carti.ribs.samples.login.LoggedOutViewAction
import com.carti.ribs.samples.login.LoggedOutViewContract
import com.carti.ribs.samples.login.LoggedOutViewState
import com.carti.ribs.samples.login.RootDependency
import com.carti.ribs.samples.login.RootSlot
import com.carti.ribs.samples.login.RootViewAction
import com.carti.ribs.samples.login.RootViewContract
import com.carti.ribs.samples.login.RootViewState
import com.carti.ribs.samples.login.TodoDetailViewAction
import com.carti.ribs.samples.login.TodoDetailViewContract
import com.carti.ribs.samples.login.TodoDetailViewState
import com.carti.ribs.samples.login.TodoListViewAction
import com.carti.ribs.samples.login.TodoListViewContract
import com.carti.ribs.samples.login.TodoListViewState

/** 테스트와 화면이 같이 쓰는 태그. iOS 샘플의 accessibilityIdentifier와 이름을 맞췄다. */
object Tags {
    const val NAME_FIELD = "nameField"
    const val LOGIN_BUTTON = "loginButton"
    const val ERROR_LABEL = "errorLabel"
    const val LOADING_INDICATOR = "loadingIndicator"
    const val WELCOME_LABEL = "welcomeLabel"
    const val LOGOUT_BUTTON = "logoutButton"
    const val SESSION_LABEL = "sessionLabel"
    const val DETAIL_TITLE = "detailTitle"
    const val TOGGLE_DONE_BUTTON = "toggleDoneButton"
    const val BACK_BUTTON = "backButton"
    fun todoRow(id: Long): String = "todoRow-$id"
}

/** 앱 최상단 의존성. 공유 코드가 RIB마다 요청하는 뷰를 Compose 구현으로 만든다. */
class AppComponent(override val authService: AuthService) : RootDependency {
    override fun makeRootView(): RootViewContract = RootScreen()
    override fun makeLoggedOutView(): LoggedOutViewContract = LoggedOutScreen()
    override fun makeLoggedInView(): LoggedInViewContract = LoggedInScreen()
    override fun makeTodoListView(): TodoListViewContract = TodoListScreen()
    override fun makeTodoDetailView(): TodoDetailViewContract = TodoDetailScreen()
}

// 뷰 계약은 "상태 하나 + 액션"이다(ADR-0027). 어댑터는 상태를 Compose 상태로 들고, 입력을 액션으로 보낸다.

/** 루트 RIB의 뷰. `content` 슬롯의 자식 화면 하나를 보여 준다. 시스템 뒤로 가기는 액티비티가 앱에 바로 넘긴다. */
class RootScreen : RootViewContract, ComposeRenderable {
    override var actions: ActionListener<RootViewAction>? = null
    private val content = ComposeScreenSlot()

    override fun render(state: RootViewState) = Unit

    override fun show(child: ViewControllable, slot: RootSlot) = content.show(child)

    override fun hide(child: ViewControllable) = content.hide(child)

    @Composable
    override fun Content() = RibSlot(content)
}

/** 로그아웃 상태 RIB의 어댑터. GC 환경이라 iOS처럼 actions를 약한 참조로 둘 필요가 없다. */
class LoggedOutScreen : LoggedOutViewContract, ComposeRenderable {
    override var actions: ActionListener<LoggedOutViewAction>? = null
    private var state: LoggedOutViewState by mutableStateOf(LoggedOutViewState())

    override fun render(state: LoggedOutViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = LoggedOutView(errorMessage = state.errorMessage, isLoading = state.isLoading) {
        actions?.onAction(LoggedOutViewAction.LoginTapped(it))
    }
}

/** 로그인 상태 RIB의 어댑터. 상세가 열려 있으면 목록 대신 상세를 [LoggedInView]의 child로 그린다. */
class LoggedInScreen : LoggedInViewContract, ComposeRenderable {
    override var actions: ActionListener<LoggedInViewAction>? = null
    private var state: LoggedInViewState by mutableStateOf(LoggedInViewState(userName = "", sessionSeconds = 0))
    private val list = ComposeScreenSlot()
    private val detail = ComposeScreenSlot()

    override fun render(state: LoggedInViewState) {
        this.state = state
    }

    override fun show(child: ViewControllable, slot: LoggedInSlot) = when (slot) {
        LoggedInSlot.list -> list.show(child)
        LoggedInSlot.detail -> detail.show(child)
    }

    override fun hide(child: ViewControllable) {
        list.hide(child)
        detail.hide(child)
    }

    @Composable
    override fun Content() = LoggedInView(
        userName = state.userName,
        sessionSeconds = state.sessionSeconds,
        onLogout = { actions?.onAction(LoggedInViewAction.LogoutTapped) },
    ) { RibSlot(if (detail.current != null) detail else list) }
}

/** 할 일 목록 RIB의 어댑터. 공유 `Todo`를 [TodoRow]로 바꿔 넘긴다. */
class TodoListScreen : TodoListViewContract, ComposeRenderable {
    override var actions: ActionListener<TodoListViewAction>? = null
    private var rows: List<TodoRow> by mutableStateOf(emptyList())

    override fun render(state: TodoListViewState) {
        rows = state.todos.map { TodoRow(it.id, it.title, it.isDone) }
    }

    @Composable
    override fun Content() = TodoListView(rows) { actions?.onAction(TodoListViewAction.TodoTapped(it)) }
}

/** 할 일 상세 RIB의 어댑터. 화면 안 뒤로 버튼과 시스템 뒤로 가기가 같은 결과(상세 닫기)를 낸다. */
class TodoDetailScreen : TodoDetailViewContract, ComposeRenderable {
    override var actions: ActionListener<TodoDetailViewAction>? = null
    private var state: TodoDetailViewState by mutableStateOf(TodoDetailViewState(title = "", isDone = false))

    override fun render(state: TodoDetailViewState) {
        this.state = state
    }

    @Composable
    override fun Content() = TodoDetailView(
        title = state.title,
        isDone = state.isDone,
        onBack = { actions?.onAction(TodoDetailViewAction.BackTapped) },
        onToggleDone = { actions?.onAction(TodoDetailViewAction.ToggleDoneTapped) },
    )
}
