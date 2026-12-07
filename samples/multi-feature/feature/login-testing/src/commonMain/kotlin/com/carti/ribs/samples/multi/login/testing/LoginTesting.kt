package com.carti.ribs.samples.multi.login.testing

import com.carti.ribs.ActionListener
import com.carti.ribs.Interactor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.login.LoginBuildable
import com.carti.ribs.samples.multi.login.LoginListener
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState

/** 마지막으로 그린 상태를 [state]에 둔다. [send]는 뷰가 사용자 입력을 보내는 것과 같다. */
class FakeLoginView : LoginViewContract {
    override var actions: ActionListener<LoginViewAction>? = null
    var state: LoginViewState? = null
        private set
    var renderCount: Int = 0
        private set

    override fun render(state: LoginViewState) {
        this.state = state
        renderCount += 1
    }

    /** 활성 구간 밖이면 받을 곳이 없으므로 계약 위반이다. */
    fun send(action: LoginViewAction) {
        val listener = checkNotNull(actions) { "Login 화면이 활성 상태가 아니다" }
        listener.onAction(action)
    }
}

/** 불린 횟수를 센다. */
class SpyLoginListener : LoginListener {
    var didLoginCalls: Int = 0
        private set

    override fun didLogin() {
        didLoginCalls += 1
    }

    var didRequestSignupCalls: Int = 0
        private set

    override fun didRequestSignup() {
        didRequestSignupCalls += 1
    }
}

/** 만든 횟수와 받은 Listener를 남기고, 빈 Interactor와 [FakeLoginView]로 된 Routing을 돌려준다. */
class MockLoginBuildable : LoginBuildable {
    val listeners = mutableListOf<LoginListener>()
    val views = mutableListOf<FakeLoginView>()

    override fun build(listener: LoginListener): ViewableRouting {
        listeners += listener
        val view = FakeLoginView().also { views += it }
        return ViewableRouter(Interactor(), view)
    }
}
