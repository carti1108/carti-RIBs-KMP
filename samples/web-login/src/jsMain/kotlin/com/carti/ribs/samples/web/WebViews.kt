@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.web

import com.carti.ribs.ActionListener
import com.carti.ribs.ViewControllable
import com.carti.ribs.samples.login.LoggedInSlot
import com.carti.ribs.samples.login.LoggedInViewAction
import com.carti.ribs.samples.login.LoggedInViewContract
import com.carti.ribs.samples.login.LoggedInViewState
import com.carti.ribs.samples.login.LoggedOutViewAction
import com.carti.ribs.samples.login.LoggedOutViewContract
import com.carti.ribs.samples.login.LoggedOutViewState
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
import com.carti.ribs.web.ScreenSlot
import com.carti.ribs.web.ViewStore
import com.carti.ribs.web.WebViewControllable

// 뷰 계약("상태 하나 + 액션", ADR-0027)을 React용 저장소로 바꾸는 웹 뷰 구현(ADR-0009).
// React는 store를 구독하고, 입력은 내보낸 함수(login, logout 등)로 전달한다. 함수는 액션을 만들어 인터랙터로 보낸다.

private fun ViewControllable.asWeb(): WebViewControllable =
    this as? WebViewControllable ?: error("${this::class.simpleName} is not a WebViewControllable")

@JsExport
class WebRootView : RootViewContract, WebViewControllable {
    override val screenKey: String = "root"
    val slot: ScreenSlot = ScreenSlot()

    @JsExport.Ignore
    override var actions: ActionListener<RootViewAction>? = null

    @JsExport.Ignore
    override fun render(state: RootViewState) = Unit

    @JsExport.Ignore
    override fun show(child: ViewControllable, slot: RootSlot) = this.slot.show(child.asWeb())

    @JsExport.Ignore
    override fun hide(child: ViewControllable) = slot.hide(child.asWeb())
}

@JsExport
class WebLoggedOutView : LoggedOutViewContract, WebViewControllable {
    override val screenKey: String = "loggedOut"
    val store: ViewStore<LoggedOutViewState> = ViewStore(LoggedOutViewState())

    @JsExport.Ignore
    override var actions: ActionListener<LoggedOutViewAction>? = null

    fun login(rawName: String) {
        actions?.onAction(LoggedOutViewAction.LoginTapped(rawName))
    }

    @JsExport.Ignore
    override fun render(state: LoggedOutViewState) = store.set(state)
}

/** 목록·상세 슬롯을 React 슬롯 하나로 보인다. 상세가 열려 있으면 상세, 아니면 목록이다. */
@JsExport
class WebLoggedInView : LoggedInViewContract, WebViewControllable {
    override val screenKey: String = "loggedIn"
    val store: ViewStore<LoggedInViewState> = ViewStore(LoggedInViewState(userName = "", sessionSeconds = 0))
    val slot: ScreenSlot = ScreenSlot()
    private var list: WebViewControllable? = null
    private var detail: WebViewControllable? = null

    @JsExport.Ignore
    override var actions: ActionListener<LoggedInViewAction>? = null

    fun logout() {
        actions?.onAction(LoggedInViewAction.LogoutTapped)
    }

    @JsExport.Ignore
    override fun render(state: LoggedInViewState) = store.set(state)

    @JsExport.Ignore
    override fun show(child: ViewControllable, slot: LoggedInSlot) {
        val view = child.asWeb()
        when (slot) {
            LoggedInSlot.list -> list = view
            LoggedInSlot.detail -> detail = view
        }
        showTop()
    }

    @JsExport.Ignore
    override fun hide(child: ViewControllable) {
        val view = child.asWeb()
        if (detail === view) detail = null
        if (list === view) list = null
        slot.hide(view)
        showTop()
    }

    private fun showTop() {
        (detail ?: list)?.let(slot::show)
    }
}

@JsExport
data class TodoItem(val id: Int, val title: String, val isDone: Boolean)

@JsExport
class TodoListState(val todos: Array<TodoItem>) {
    // Array는 내용 비교를 하지 않으므로 직접 정의해 같은 목록이면 다시 그리지 않게 한다
    override fun equals(other: Any?): Boolean = other is TodoListState && other.todos.contentEquals(todos)
    override fun hashCode(): Int = todos.contentHashCode()
}

@JsExport
class WebTodoListView : TodoListViewContract, WebViewControllable {
    override val screenKey: String = "todoList"
    val store: ViewStore<TodoListState> = ViewStore(TodoListState(emptyArray()))

    @JsExport.Ignore
    override var actions: ActionListener<TodoListViewAction>? = null

    fun select(id: Int) {
        actions?.onAction(TodoListViewAction.TodoTapped(id.toLong()))
    }

    @JsExport.Ignore
    override fun render(state: TodoListViewState) =
        store.set(TodoListState(state.todos.map { TodoItem(it.id.toInt(), it.title, it.isDone) }.toTypedArray()))
}

@JsExport
data class TodoDetailState(val title: String, val isDone: Boolean)

@JsExport
class WebTodoDetailView : TodoDetailViewContract, WebViewControllable {
    override val screenKey: String = "todoDetail"
    val store: ViewStore<TodoDetailState> = ViewStore(TodoDetailState(title = "", isDone = false))

    @JsExport.Ignore
    override var actions: ActionListener<TodoDetailViewAction>? = null

    fun toggleDone() {
        actions?.onAction(TodoDetailViewAction.ToggleDoneTapped)
    }

    fun back() {
        actions?.onAction(TodoDetailViewAction.BackTapped)
    }

    @JsExport.Ignore
    override fun render(state: TodoDetailViewState) = store.set(TodoDetailState(state.title, state.isDone))
}
