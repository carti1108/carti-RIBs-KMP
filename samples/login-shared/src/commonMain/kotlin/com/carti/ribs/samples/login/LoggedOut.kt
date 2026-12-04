@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Dependency
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouter
import com.carti.ribs.checkMainThread
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/** 로그아웃 화면 상태 한 벌. 필드를 한 번에 넘겨 플랫폼이 중간 상태를 그리지 않게 한다. 웹은 이 타입을 그대로 쓴다. */
@JsExport
@Serializable
data class LoggedOutViewState(val isLoading: Boolean = false, val errorMessage: String? = null)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface LoggedOutViewAction {
    @Serializable
    data class LoginTapped(val rawName: String) : LoggedOutViewAction
}

/** 뷰 계약(ADR-0027). 플랫폼 뷰나 채널 뷰가 구현한다. 메인 스레드에서만 불린다(ADR-0007). */
typealias LoggedOutViewContract = StateView<LoggedOutViewState, LoggedOutViewAction>

interface LoggedOutDependency : Dependency {
    val authService: AuthService
    fun makeLoggedOutView(): LoggedOutViewContract
}

/** 자식 → 부모: 사용자 의도로 표현한다. 라우팅은 부모가 정한다. */
interface LoggedOutListener {
    fun didLogin(userName: String)
}

class LoggedOutBuilder(dependency: LoggedOutDependency) : Builder<LoggedOutDependency>(dependency) {
    fun build(listener: LoggedOutListener): LoggedOutRouter {
        val view = dependency.makeLoggedOutView()
        val interactor = LoggedOutInteractor(view, dependency.authService, listener)
        return LoggedOutRouter(interactor, view)
    }
}

/**
 * 뷰 입력을 로그인 의도로 해석하고, 로그인 요청을 활성 구간 스코프에서 실행한다. 비활성화되면 요청이 취소된다.
 * 뷰 호출은 코루틴에서 올 수 있으므로 [checkMainThread]로 메인 스레드인지 확인한다(ADR-0007).
 */
class LoggedOutInteractor(
    presenter: LoggedOutViewContract,
    private val authService: AuthService,
    private val listener: LoggedOutListener,
) : PresentableInteractor<LoggedOutViewContract>(presenter) {
    private var loginJob: Job? = null
    private var state = LoggedOutViewState()

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        render(state)
    }

    override fun willResignActive() {
        presenter.actions = null
        loginJob = null
    }

    private fun handle(action: LoggedOutViewAction) {
        when (action) {
            is LoggedOutViewAction.LoginTapped -> didTapLogin(action.rawName)
        }
    }

    private fun didTapLogin(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) {
            render(state.copy(errorMessage = EMPTY_NAME_ERROR))
            return
        }
        render(state.copy(errorMessage = null))
        login(name)
    }

    private fun login(userName: String) {
        if (loginJob?.isActive == true) return
        // 활성 구간 스코프는 메인 디스패처라 결과도 메인 스레드에서 받는다.
        loginJob = coroutineScope.launch {
            render(state.copy(isLoading = true))
            when (val result = authService.signIn(userName)) {
                is AuthResult.Success -> {
                    render(state.copy(isLoading = false))
                    listener.didLogin(result.userName)
                }
                is AuthResult.Failure -> render(state.copy(isLoading = false, errorMessage = result.message))
            }
        }
    }

    private fun render(next: LoggedOutViewState) {
        checkMainThread("LoggedOutViewContract.render")
        state = next
        presenter.render(next)
    }

    companion object {
        const val EMPTY_NAME_ERROR: String = "이름을 입력하세요"
    }
}

class LoggedOutRouter(interactor: LoggedOutInteractor, view: LoggedOutViewContract) :
    ViewableRouter<LoggedOutInteractor, LoggedOutViewContract>(interactor, view)
