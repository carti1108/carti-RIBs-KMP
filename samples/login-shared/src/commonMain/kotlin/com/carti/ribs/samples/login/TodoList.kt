package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Dependency
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouter
import com.carti.ribs.checkMainThread
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class TodoListViewState(val todos: List<Todo>)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface TodoListViewAction {
    @Serializable
    data class TodoTapped(val id: Long) : TodoListViewAction
}

/** 뷰 계약(ADR-0027). */
typealias TodoListViewContract = StateView<TodoListViewState, TodoListViewAction>

interface TodoListDependency : Dependency {
    val todoStore: TodoStore
    fun makeTodoListView(): TodoListViewContract
}

interface TodoListListener {
    fun didSelectTodo(id: Long)
}

class TodoListBuilder(dependency: TodoListDependency) : Builder<TodoListDependency>(dependency) {
    fun build(listener: TodoListListener): TodoListRouter {
        val view = dependency.makeTodoListView()
        return TodoListRouter(TodoListInteractor(view, dependency.todoStore, listener), view)
    }
}

/** 저장소의 목록을 구독해 뷰를 갱신한다. 구독은 활성 구간(메인 디스패처)에서만 돈다. */
class TodoListInteractor(
    presenter: TodoListViewContract,
    private val todoStore: TodoStore,
    private val listener: TodoListListener,
) : PresentableInteractor<TodoListViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        presenter.render(TodoListViewState(todoStore.todos.value))
        coroutineScope.launch {
            todoStore.todos.collect { todos ->
                checkMainThread("TodoListInteractor.render")
                presenter.render(TodoListViewState(todos))
            }
        }
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: TodoListViewAction) {
        when (action) {
            is TodoListViewAction.TodoTapped -> listener.didSelectTodo(action.id)
        }
    }
}

class TodoListRouter(interactor: TodoListInteractor, view: TodoListViewContract) :
    ViewableRouter<TodoListInteractor, TodoListViewContract>(interactor, view)
