@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.web

import com.carti.ribs.ActionListener
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState
import com.carti.ribs.samples.multi.root.MultiFeatureApp
import com.carti.ribs.samples.multi.root.RootDependency
import com.carti.ribs.samples.multi.root.RootSlot
import com.carti.ribs.samples.multi.root.RootViewAction
import com.carti.ribs.samples.multi.root.RootViewContract
import com.carti.ribs.samples.multi.root.RootViewState
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewState
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.SignupViewState
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.TodoViewState
import com.carti.ribs.web.ScreenSlot
import com.carti.ribs.web.ViewStore
import com.carti.ribs.web.WebViewControllable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// 뷰 계약을 화면 상태 스냅숏(ViewStore)으로 바꾸는 웹 구현(ADR-0009).
// React는 store를 구독하고 입력은 내보낸 함수로 전달한다.

/**
 * React 앱의 진입점. 루트 RIB을 [rootSlot]에 붙인다.
 * StrictMode의 이중 마운트와 겹치지 않도록 컴포넌트 밖(main.tsx)에서 [start]·[stop]을 부른다.
 * 할 일 목록은 [todoBaseUrl] 아래 `/todos`로 실제 요청을 보내 가져온다(ADR-0013).
 * 로그인한 이름은 메모리 저장소에 둔다. 페이지를 새로 고치면 다시 로그인한다(ADR-0017).
 */
@JsExport
class WebMultiFeatureApp(todoBaseUrl: String) {
    val rootSlot: ScreenSlot = ScreenSlot()
    private val app = MultiFeatureApp(WebAppComponent(), todoBaseUrl, MemorySecureStorage())

    fun start() {
        app.start(
            object : ViewHost<RootViewContract> {
                override fun show(view: RootViewContract) = rootSlot.show(view as WebRootView)
                override fun hide(view: RootViewContract) = rootSlot.hide(view as WebRootView)
            },
        )
    }

    fun handleBack(): Boolean = app.handleBackPress()

    fun stop() = app.stop()
}

private class WebAppComponent : RootDependency {
    override fun makeRootView(): RootViewContract = WebRootView()
    override fun makeLoginView(): LoginViewContract = WebLoginView()
    override fun makeSignupView(): SignupViewContract = WebSignupView()
    override fun makeTodoView(): TodoViewContract = WebTodoView()
    override fun makeSettingsView(): SettingsViewContract = WebSettingsView()
}

private fun ViewControllable.asWeb(): WebViewControllable =
    this as? WebViewControllable ?: error("${this::class.simpleName} is not a WebViewControllable")

@JsExport
class WebRootView : RootViewContract, WebViewControllable {
    override val screenKey: String = "root"
    val slot: ScreenSlot = ScreenSlot()
    private var main: WebViewControllable? = null
    private var overlay: WebViewControllable? = null

    @JsExport.Ignore
    override var actions: ActionListener<RootViewAction>? = null

    @JsExport.Ignore
    override fun render(state: RootViewState) = Unit

    /** React 슬롯 하나에 overlay(설정)가 있으면 그것을, 없으면 main을 보인다. */
    @JsExport.Ignore
    override fun show(child: ViewControllable, slot: RootSlot) {
        val view = child.asWeb()
        when (slot) {
            RootSlot.main -> main = view
            RootSlot.overlay -> overlay = view
        }
        showTop()
    }

    @JsExport.Ignore
    override fun hide(child: ViewControllable) {
        val view = child.asWeb()
        if (main === view) main = null
        if (overlay === view) overlay = null
        slot.hide(view)
        showTop()
    }

    private fun showTop() {
        (overlay ?: main)?.let(slot::show)
    }
}

@JsExport
class WebLoginView : LoginViewContract, WebViewControllable {
    override val screenKey: String = "login"
    val store: ViewStore<LoginViewState> = ViewStore(LoginViewState())

    @JsExport.Ignore
    override var actions: ActionListener<LoginViewAction>? = null

    fun login(rawName: String) {
        actions?.onAction(LoginViewAction.LoginTapped(rawName))
    }

    fun signup() {
        actions?.onAction(LoginViewAction.SignupTapped)
    }

    @JsExport.Ignore
    override fun render(state: LoginViewState) = store.set(state)
}

@JsExport
class WebSignupView : SignupViewContract, WebViewControllable {
    override val screenKey: String = "signup"
    val store: ViewStore<SignupViewState> = ViewStore(SignupViewState())

    @JsExport.Ignore
    override var actions: ActionListener<SignupViewAction>? = null

    fun signup(rawName: String) {
        actions?.onAction(SignupViewAction.SignupTapped(rawName))
    }

    fun cancel() {
        actions?.onAction(SignupViewAction.CancelTapped)
    }

    @JsExport.Ignore
    override fun render(state: SignupViewState) = store.set(state)
}

@JsExport
class WebTodoView : TodoViewContract, WebViewControllable {
    override val screenKey: String = "todo"
    val store: ViewStore<TodoViewState> = ViewStore(TodoViewState(userName = "", items = emptyArray(), isLoading = false, errorMessage = null, notice = null))

    @JsExport.Ignore
    override var actions: ActionListener<TodoViewAction>? = null

    fun toggle(id: Int) {
        actions?.onAction(TodoViewAction.ToggleTapped(id))
    }

    fun openSettings() {
        actions?.onAction(TodoViewAction.SettingsTapped)
    }

    fun retry() {
        actions?.onAction(TodoViewAction.RetryTapped)
    }

    /** React 뷰가 클립보드에 쓴 결과(ADR-0016). */
    fun copied(succeeded: Boolean) {
        actions?.onAction(TodoViewAction.ListCopied(succeeded))
    }

    /** React 뷰가 고르거나 끌어다 놓은 파일의 앞부분 텍스트(ADR-0016). */
    fun fileReceived(name: String, text: String) {
        actions?.onAction(TodoViewAction.FileReceived(name, text))
    }

    @JsExport.Ignore
    override fun render(state: TodoViewState) = store.set(state)
}

@JsExport
class WebSettingsView : SettingsViewContract, WebViewControllable {
    override val screenKey: String = "settings"
    val store: ViewStore<SettingsViewState> = ViewStore(SettingsViewState(userName = ""))

    @JsExport.Ignore
    override var actions: ActionListener<SettingsViewAction>? = null

    fun logout() {
        actions?.onAction(SettingsViewAction.LogoutTapped)
    }

    fun close() {
        actions?.onAction(SettingsViewAction.CloseTapped)
    }

    @JsExport.Ignore
    override fun render(state: SettingsViewState) = store.set(state)
}
