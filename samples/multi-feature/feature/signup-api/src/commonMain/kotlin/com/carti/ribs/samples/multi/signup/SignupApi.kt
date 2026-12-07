@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.signup

import com.carti.ribs.Dependency
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCase
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// 가입 피처의 공개 계약. 구현은 signup-impl에 있다.

@JsExport
@Serializable
data class SignupViewState(val errorMessage: String? = null)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface SignupViewAction {
    @Serializable
    data class SignupTapped(val rawName: String) : SignupViewAction

    @Serializable
    data object CancelTapped : SignupViewAction
}

/** 뷰 계약(ADR-0027). */
typealias SignupViewContract = StateView<SignupViewState, SignupViewAction>

/** 플랫폼이 구현하는 부분. 뷰만 만든다. */
interface SignupViewFactory {
    fun makeSignupView(): SignupViewContract
}

interface SignupDependency : Dependency, SignupViewFactory {
    val signUpUseCase: SignUpUseCase
}

interface SignupListener {
    /** 현재 사용자가 정해졌다. */
    fun didSignUp()
    fun didCancelSignup()
}

interface SignupBuildable {
    fun build(listener: SignupListener): ViewableRouting
}
