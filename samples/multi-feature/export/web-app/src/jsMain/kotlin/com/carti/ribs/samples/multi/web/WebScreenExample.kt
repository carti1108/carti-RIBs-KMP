@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.web

import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.example.ExampleHostView
import com.carti.ribs.samples.multi.example.ExampleScreen
import com.carti.ribs.samples.multi.example.ExampleViewFactory
import com.carti.ribs.samples.multi.example.ScreenExample
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.web.ScreenSlot
import com.carti.ribs.web.WebViewControllable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/**
 * 화면 하나만 띄우는 웹 Example(ADR-0029). React 앱이 `?example=<화면>`으로 열면 [WebMultiFeatureApp] 대신 이것을 쓴다.
 * 화면 이름은 `login`, `signup`, `todo`, `settings`다. 다른 이름이면 계약 위반으로 실패한다.
 */
@JsExport
class WebScreenExample(screen: String) {
    val rootSlot: ScreenSlot = ScreenSlot()
    private val example = ScreenExample(
        ExampleScreen.entries.firstOrNull { it.name == screen } ?: throw IllegalArgumentException("Unknown example screen: $screen"),
        WebExampleViews,
        WebExampleHostView(),
    )

    fun start() {
        example.start(
            object : ViewHost<ExampleHostView> {
                override fun show(view: ExampleHostView) = rootSlot.show(view as WebExampleHostView)
                override fun hide(view: ExampleHostView) = rootSlot.hide(view as WebExampleHostView)
            },
        )
    }

    fun stop() = example.stop()
}

private object WebExampleViews : ExampleViewFactory {
    override fun makeLoginView(): LoginViewContract = WebLoginView()
    override fun makeSignupView(): SignupViewContract = WebSignupView()
    override fun makeTodoView(): TodoViewContract = WebTodoView()
    override fun makeSettingsView(): SettingsViewContract = WebSettingsView()
}

/** 화면 하나를 담는 자리. React는 루트 화면과 같은 방식으로 [slot]을 그린다. */
@JsExport
class WebExampleHostView : ExampleHostView, WebViewControllable {
    override val screenKey: String = "example"
    val slot: ScreenSlot = ScreenSlot()

    @JsExport.Ignore
    override fun show(child: ViewControllable) {
        slot.show(child as? WebViewControllable ?: error("${child::class.simpleName} is not a WebViewControllable"))
    }

    @JsExport.Ignore
    override fun hide(child: ViewControllable) {
        (child as? WebViewControllable)?.let(slot::hide)
    }
}
