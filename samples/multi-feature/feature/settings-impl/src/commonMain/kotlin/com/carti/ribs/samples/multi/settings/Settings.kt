package com.carti.ribs.samples.multi.settings

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.checkMainThread
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import kotlinx.coroutines.launch

class SettingsBuilder(dependency: SettingsDependency) : Builder<SettingsDependency>(dependency), SettingsBuildable {
    override fun build(listener: SettingsListener): ViewableRouting {
        val view = dependency.makeSettingsView()
        return SettingsRouter(SettingsInteractor(view, dependency.observeCurrentUserUseCase, listener), view)
    }
}

/** 현재 사용자를 구독해 이름을 그린다. 로그아웃해 사용자가 없어지면 다시 그리지 않는다(곧 떨어진다). */
class SettingsInteractor(
    presenter: SettingsViewContract,
    private val observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val listener: SettingsListener,
) : PresentableInteractor<SettingsViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        coroutineScope.launch {
            observeCurrentUserUseCase.execute().collect { user ->
                if (user == null) return@collect
                checkMainThread("SettingsViewContract.render")
                presenter.render(SettingsViewState(user.name.value))
            }
        }
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: SettingsViewAction) {
        when (action) {
            SettingsViewAction.LogoutTapped -> didTapLogout()
            SettingsViewAction.CloseTapped -> didTapClose()
        }
    }

    private fun didTapLogout() {
        listener.didRequestLogout()
    }

    private fun didTapClose() {
        listener.didCloseSettings()
    }
}

class SettingsRouter(interactor: SettingsInteractor, view: SettingsViewContract) :
    ViewableRouter<SettingsInteractor, SettingsViewContract>(interactor, view)
