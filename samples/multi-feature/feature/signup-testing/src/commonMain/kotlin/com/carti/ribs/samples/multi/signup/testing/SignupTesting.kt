package com.carti.ribs.samples.multi.signup.testing

import com.carti.ribs.ActionListener
import com.carti.ribs.Interactor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.signup.SignupBuildable
import com.carti.ribs.samples.multi.signup.SignupListener
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.SignupViewState

/** 마지막으로 그린 상태를 [state]에 둔다. [send]는 뷰가 사용자 입력을 보내는 것과 같다. */
class FakeSignupView : SignupViewContract {
    override var actions: ActionListener<SignupViewAction>? = null
    var state: SignupViewState? = null
        private set
    var renderCount: Int = 0
        private set

    override fun render(state: SignupViewState) {
        this.state = state
        renderCount += 1
    }

    /** 활성 구간 밖이면 받을 곳이 없으므로 계약 위반이다. */
    fun send(action: SignupViewAction) {
        val listener = checkNotNull(actions) { "Signup 화면이 활성 상태가 아니다" }
        listener.onAction(action)
    }
}

/** 불린 횟수를 센다. */
class SpySignupListener : SignupListener {
    var didSignUpCalls: Int = 0
        private set

    override fun didSignUp() {
        didSignUpCalls += 1
    }

    var didCancelSignupCalls: Int = 0
        private set

    override fun didCancelSignup() {
        didCancelSignupCalls += 1
    }
}

/** 만든 횟수와 받은 Listener를 남기고, 빈 Interactor와 [FakeSignupView]로 된 Routing을 돌려준다. */
class MockSignupBuildable : SignupBuildable {
    val listeners = mutableListOf<SignupListener>()
    val views = mutableListOf<FakeSignupView>()

    override fun build(listener: SignupListener): ViewableRouting {
        listeners += listener
        val view = FakeSignupView().also { views += it }
        return ViewableRouter(Interactor(), view)
    }
}
