package com.carti.ribs.samples.multi.settings.testing

import com.carti.ribs.ActionListener
import com.carti.ribs.Interactor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.settings.SettingsBuildable
import com.carti.ribs.samples.multi.settings.SettingsListener
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewState

/** 마지막으로 그린 상태를 [state]에 둔다. [send]는 뷰가 사용자 입력을 보내는 것과 같다. */
class FakeSettingsView : SettingsViewContract {
    override var actions: ActionListener<SettingsViewAction>? = null
    var state: SettingsViewState? = null
        private set
    var renderCount: Int = 0
        private set

    override fun render(state: SettingsViewState) {
        this.state = state
        renderCount += 1
    }

    /** 활성 구간 밖이면 받을 곳이 없으므로 계약 위반이다. */
    fun send(action: SettingsViewAction) {
        val listener = checkNotNull(actions) { "Settings 화면이 활성 상태가 아니다" }
        listener.onAction(action)
    }
}

/** 불린 횟수를 센다. */
class SpySettingsListener : SettingsListener {
    var didRequestLogoutCalls: Int = 0
        private set

    override fun didRequestLogout() {
        didRequestLogoutCalls += 1
    }

    var didCloseSettingsCalls: Int = 0
        private set

    override fun didCloseSettings() {
        didCloseSettingsCalls += 1
    }
}

/** 만든 횟수와 받은 Listener를 남기고, 빈 Interactor와 [FakeSettingsView]로 된 Routing을 돌려준다. */
class MockSettingsBuildable : SettingsBuildable {
    val listeners = mutableListOf<SettingsListener>()
    val views = mutableListOf<FakeSettingsView>()

    override fun build(listener: SettingsListener): ViewableRouting {
        listeners += listener
        val view = FakeSettingsView().also { views += it }
        return ViewableRouter(Interactor(), view)
    }
}
