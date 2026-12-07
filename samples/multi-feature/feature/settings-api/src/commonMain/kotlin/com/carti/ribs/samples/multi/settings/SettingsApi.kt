@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.settings

import com.carti.ribs.Dependency
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// 설정 피처의 공개 계약. 구현은 settings-impl에 있다.

@JsExport
@Serializable
data class SettingsViewState(val userName: String)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface SettingsViewAction {
    @Serializable
    data object LogoutTapped : SettingsViewAction

    @Serializable
    data object CloseTapped : SettingsViewAction
}

/** 뷰 계약(ADR-0027). */
typealias SettingsViewContract = StateView<SettingsViewState, SettingsViewAction>

/** 플랫폼이 구현하는 부분. 뷰만 만든다. */
interface SettingsViewFactory {
    fun makeSettingsView(): SettingsViewContract
}

interface SettingsDependency : Dependency, SettingsViewFactory {
    val observeCurrentUserUseCase: ObserveCurrentUserUseCase
}

interface SettingsListener {
    fun didRequestLogout()
    fun didCloseSettings()
}

interface SettingsBuildable {
    fun build(listener: SettingsListener): ViewableRouting
}
