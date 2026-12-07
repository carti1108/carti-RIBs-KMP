@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.login

import com.carti.ribs.Dependency
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.SignInUseCase
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// 로그인 피처의 공개 계약. 부모 RIB과 플랫폼 뷰는 이 모듈만 안다. 구현은 login-impl에 있다.

/** 화면 상태 한 벌. */
@JsExport
@Serializable
data class LoginViewState(val errorMessage: String? = null)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface LoginViewAction {
    @Serializable
    data class LoginTapped(val rawName: String) : LoginViewAction

    @Serializable
    data object SignupTapped : LoginViewAction
}

/** 뷰 계약(ADR-0027). 메인 스레드에서만 불린다(ADR-0007). */
typealias LoginViewContract = StateView<LoginViewState, LoginViewAction>

/** 플랫폼이 구현하는 부분. 뷰만 만든다. */
interface LoginViewFactory {
    fun makeLoginView(): LoginViewContract
}

/** 부모가 제공해야 하는 의존성. UseCase는 조립하는 쪽(app-root)이 넣는다(ADR-0029). */
interface LoginDependency : Dependency, LoginViewFactory {
    val signInUseCase: SignInUseCase
}

/** 자식 → 부모: 사용자 의도. */
interface LoginListener {
    /** 현재 사용자가 정해졌다. 이름은 `ObserveCurrentUserUseCase`로 본다. */
    fun didLogin()
    fun didRequestSignup()
}

/** RIBs-iOS의 `Buildable`. 부모는 구현 타입 대신 이 인터페이스로 자식을 만든다. */
interface LoginBuildable {
    fun build(listener: LoginListener): ViewableRouting
}
