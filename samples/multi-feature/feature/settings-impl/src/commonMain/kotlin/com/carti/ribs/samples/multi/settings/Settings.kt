package com.carti.ribs.samples.multi.settings

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.checkMainThread

class SettingsBuilder(dependency: SettingsDependency) : Builder<SettingsDependency>(dependency), SettingsBuildable {
    override fun build(listener: SettingsListener, userName: String): ViewableRouting {
        val view = dependency.makeSettingsView()
        return SettingsRouter(SettingsInteractor(view, listener, userName), view)
    }
}

class SettingsInteractor(
    presenter: SettingsViewContract,
    private val listener: SettingsListener,
    private val userName: String,
) : PresentableInteractor<SettingsViewContract>(presenter) {
    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        checkMainThread("SettingsViewContract.render")
        presenter.render(SettingsViewState(userName))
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
