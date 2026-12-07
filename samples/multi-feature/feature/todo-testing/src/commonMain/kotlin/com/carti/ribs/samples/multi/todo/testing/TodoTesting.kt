package com.carti.ribs.samples.multi.todo.testing

import com.carti.ribs.ActionListener
import com.carti.ribs.Interactor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.todo.TodoBuildable
import com.carti.ribs.samples.multi.todo.TodoListener
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.TodoViewState

/** 마지막으로 그린 상태를 [state]에 둔다. [send]는 뷰가 사용자 입력을 보내는 것과 같다. */
class FakeTodoView : TodoViewContract {
    override var actions: ActionListener<TodoViewAction>? = null
    var state: TodoViewState? = null
        private set
    var renderCount: Int = 0
        private set

    override fun render(state: TodoViewState) {
        this.state = state
        renderCount += 1
    }

    /** 활성 구간 밖이면 받을 곳이 없으므로 계약 위반이다. */
    fun send(action: TodoViewAction) {
        val listener = checkNotNull(actions) { "Todo 화면이 활성 상태가 아니다" }
        listener.onAction(action)
    }
}

/** 불린 횟수를 센다. */
class SpyTodoListener : TodoListener {
    var didRequestSettingsCalls: Int = 0
        private set

    override fun didRequestSettings() {
        didRequestSettingsCalls += 1
    }

    var didRequireSignInCalls: Int = 0
        private set

    override fun didRequireSignIn() {
        didRequireSignInCalls += 1
    }
}

/** 만든 횟수와 받은 Listener를 남기고, 빈 Interactor와 [FakeTodoView]로 된 Routing을 돌려준다. */
class MockTodoBuildable : TodoBuildable {
    val listeners = mutableListOf<TodoListener>()
    val views = mutableListOf<FakeTodoView>()

    override fun build(listener: TodoListener): ViewableRouting {
        listeners += listener
        val view = FakeTodoView().also { views += it }
        return ViewableRouter(Interactor(), view)
    }
}
