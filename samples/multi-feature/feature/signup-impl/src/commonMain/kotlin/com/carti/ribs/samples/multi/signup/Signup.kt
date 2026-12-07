package com.carti.ribs.samples.multi.signup

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.checkMainThread
import com.carti.ribs.samples.multi.auth.domain.SignInResult
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCase
import kotlinx.coroutines.launch

class SignupBuilder(dependency: SignupDependency) : Builder<SignupDependency>(dependency), SignupBuildable {
    override fun build(listener: SignupListener): ViewableRouting {
        val view = dependency.makeSignupView()
        return SignupRouter(SignupInteractor(view, dependency.signUpUseCase, listener), view)
    }
}

class SignupInteractor(
    presenter: SignupViewContract,
    private val signUpUseCase: SignUpUseCase,
    private val listener: SignupListener,
) : PresentableInteractor<SignupViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        render(SignupViewState())
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: SignupViewAction) {
        when (action) {
            is SignupViewAction.SignupTapped -> didTapSignup(action.rawName)
            SignupViewAction.CancelTapped -> didTapCancel()
        }
    }

    private fun didTapSignup(rawName: String) {
        coroutineScope.launch {
            when (signUpUseCase.execute(rawName)) {
                SignInResult.InvalidName -> render(SignupViewState(errorMessage = EMPTY_NAME_ERROR))
                is SignInResult.SignedIn -> {
                    render(SignupViewState())
                    listener.didSignUp()
                }
            }
        }
    }

    private fun didTapCancel() {
        listener.didCancelSignup()
    }

    private fun render(state: SignupViewState) {
        checkMainThread("SignupViewContract.render")
        presenter.render(state)
    }

    companion object {
        const val EMPTY_NAME_ERROR: String = "이름을 입력하세요"
    }
}

class SignupRouter(interactor: SignupInteractor, view: SignupViewContract) :
    ViewableRouter<SignupInteractor, SignupViewContract>(interactor, view)
