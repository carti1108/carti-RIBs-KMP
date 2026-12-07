package com.carti.ribs.samples.multi.android

import androidx.compose.runtime.Composable
import com.carti.ribs.ActionListener
import com.carti.ribs.ViewControllable
import com.carti.ribs.compose.ComposeRenderable
import com.carti.ribs.compose.ComposeScreenSlot
import com.carti.ribs.compose.RibSlot
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.root.RootDependency
import com.carti.ribs.samples.multi.root.RootSlot
import com.carti.ribs.samples.multi.root.RootViewAction
import com.carti.ribs.samples.multi.root.RootViewContract
import com.carti.ribs.samples.multi.root.RootViewState
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.todo.TodoViewContract

// 앱 루트 화면과 조립. 피처 화면은 android-ui에 있다.

/** 앱 최상단 의존성. 피처마다 선언한 뷰 생성 함수를 Compose 화면으로 채운다. */
class AppComponent : RootDependency {
    override fun makeRootView(): RootViewContract = RootScreen()
    override fun makeLoginView(): LoginViewContract = LoginScreen()
    override fun makeSignupView(): SignupViewContract = SignupScreen()
    override fun makeTodoView(): TodoViewContract = TodoScreen()
    override fun makeSettingsView(): SettingsViewContract = SettingsScreen()
}

class RootScreen : RootViewContract, ComposeRenderable {
    override var actions: ActionListener<RootViewAction>? = null
    private val main = ComposeScreenSlot()
    private val overlay = ComposeScreenSlot()

    override fun render(state: RootViewState) = Unit

    override fun show(child: ViewControllable, slot: RootSlot) = when (slot) {
        RootSlot.main -> main.show(child)
        RootSlot.overlay -> overlay.show(child)
    }

    override fun hide(child: ViewControllable) {
        main.hide(child)
        overlay.hide(child)
    }

    @Composable
    override fun Content() = RibSlot(if (overlay.current != null) overlay else main)
}
