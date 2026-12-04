package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Dependency
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouter
import kotlinx.serialization.Serializable

@Serializable
data class TodoDetailViewState(val title: String, val isDone: Boolean)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface TodoDetailViewAction {
    @Serializable
    data object ToggleDoneTapped : TodoDetailViewAction

    @Serializable
    data object BackTapped : TodoDetailViewAction
}

/** 뷰 계약(ADR-0027). */
typealias TodoDetailViewContract = StateView<TodoDetailViewState, TodoDetailViewAction>

interface TodoDetailDependency : Dependency {
    val todoStore: TodoStore
    fun makeTodoDetailView(): TodoDetailViewContract
}

/** 자식 → 부모: 상세를 닫아 달라는 의도. 닫는 일(라우팅)은 부모가 한다. */
interface TodoDetailListener {
    fun didRequestCloseDetail()
}

class TodoDetailBuilder(dependency: TodoDetailDependency) : Builder<TodoDetailDependency>(dependency) {
    /** [todoId]가 저장소에 없으면 null을 돌려준다(복원 시 사라진 항목 등). */
    fun build(listener: TodoDetailListener, todoId: Long): TodoDetailRouter? {
        if (dependency.todoStore.find(todoId) == null) return null
        val view = dependency.makeTodoDetailView()
        val interactor = TodoDetailInteractor(view, todoId, dependency.todoStore, listener)
        return TodoDetailRouter(interactor, view, todoId)
    }
}

/** 완료 표시를 바꾸면 저장소를 거쳐 목록에도 반영된다. */
class TodoDetailInteractor(
    presenter: TodoDetailViewContract,
    private val todoId: Long,
    private val todoStore: TodoStore,
    private val listener: TodoDetailListener,
) : PresentableInteractor<TodoDetailViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        render()
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: TodoDetailViewAction) {
        when (action) {
            TodoDetailViewAction.ToggleDoneTapped -> {
                todoStore.toggle(todoId)
                render()
            }
            TodoDetailViewAction.BackTapped -> listener.didRequestCloseDetail()
        }
    }

    private fun render() {
        val todo = checkNotNull(todoStore.find(todoId)) { "Todo $todoId disappeared while its detail was open" }
        presenter.render(TodoDetailViewState(todo.title, todo.isDone))
    }
}

class TodoDetailRouter(interactor: TodoDetailInteractor, view: TodoDetailViewContract, val todoId: Long) :
    ViewableRouter<TodoDetailInteractor, TodoDetailViewContract>(interactor, view)
