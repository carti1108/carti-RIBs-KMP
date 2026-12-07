package com.carti.ribs.samples.multi.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.checkMainThread
import com.carti.ribs.samples.multi.auth.domain.SignInResult
import com.carti.ribs.samples.multi.auth.domain.SignInUseCase
import kotlinx.coroutines.launch

class LoginBuilder(dependency: LoginDependency) : Builder<LoginDependency>(dependency), LoginBuildable {
    override fun build(listener: LoginListener): ViewableRouting {
        val view = dependency.makeLoginView()
        return LoginRouter(LoginInteractor(view, dependency.signInUseCase, listener), view)
    }
}

/** 로그인 UseCase가 이름을 거절하면 오류를, 받아들이면 부모에게 알린다. 라우팅은 부모가 정한다. */
class LoginInteractor(
    presenter: LoginViewContract,
    private val signInUseCase: SignInUseCase,
    private val listener: LoginListener,
) : PresentableInteractor<LoginViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        render(LoginViewState())
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: LoginViewAction) {
        when (action) {
            is LoginViewAction.LoginTapped -> didTapLogin(action.rawName)
            LoginViewAction.SignupTapped -> didTapSignup()
        }
    }

    private fun didTapLogin(rawName: String) {
        coroutineScope.launch {
            when (signInUseCase.execute(rawName)) {
                SignInResult.InvalidName -> render(LoginViewState(errorMessage = EMPTY_NAME_ERROR))
                is SignInResult.SignedIn -> {
                    render(LoginViewState())
                    listener.didLogin()
                }
            }
        }
    }

    private fun didTapSignup() {
        listener.didRequestSignup()
    }

    private fun render(state: LoginViewState) {
        checkMainThread("LoginViewContract.render")
        presenter.render(state)
    }

    companion object {
        const val EMPTY_NAME_ERROR: String = "이름을 입력하세요"
    }
}

class LoginRouter(interactor: LoginInteractor, view: LoginViewContract) :
    ViewableRouter<LoginInteractor, LoginViewContract>(interactor, view)
