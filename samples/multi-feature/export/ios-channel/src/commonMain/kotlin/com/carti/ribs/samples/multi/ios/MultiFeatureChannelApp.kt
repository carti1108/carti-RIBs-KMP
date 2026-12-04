package com.carti.ribs.samples.multi.ios

import com.carti.ribs.channel.ChannelViewHost
import com.carti.ribs.channel.SlotChannelView
import com.carti.ribs.channel.StateChannelView
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewContract
import com.carti.ribs.samples.multi.login.LoginViewState
import com.carti.ribs.samples.multi.root.MultiFeatureApp
import com.carti.ribs.samples.multi.root.RootDependency
import com.carti.ribs.samples.multi.root.RootViewAction
import com.carti.ribs.samples.multi.root.RootViewContract
import com.carti.ribs.samples.multi.root.RootViewState
import com.carti.ribs.samples.multi.securestorage.channel.ChannelSecureStorage
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewContract
import com.carti.ribs.samples.multi.settings.SettingsViewState
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewContract
import com.carti.ribs.samples.multi.signup.SignupViewState
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewContract
import com.carti.ribs.samples.multi.todo.TodoViewState

/**
 * 채널로 그리는 multi-feature 앱의 진입점(ADR-0021). 셸은 이 클래스만 본다.
 *
 * - 코어 → 셸: 생성자에 넘긴 [onMessage]가 wire 메시지(JSON 문자열)를 받는다. 화면(`mount`·`render`·`unmount`)과 셸 기능 요청(`request`)이 온다.
 * - 셸 → 코어: [send]로 셸의 메시지(`action`, `response`)를 넘긴다. [onMessage] 안에서 불러도 된다.
 * - 로그인한 이름은 셸 기능 `SecureStorage`(iOS Keychain)에 둔다(ADR-0023). 셸이 처리하지 않으면 다시 로그인한다.
 * - [todoBaseUrl]이 null이면 샘플 서버를 쓴다. 모두 메인 스레드에서 부른다(ADR-0005).
 */
class MultiFeatureChannelApp(todoBaseUrl: String?, onMessage: (String) -> Unit) {
    private val channel = WireChannel(onMessage)
    private val app = MultiFeatureApp(ChannelRootDependency(channel), todoBaseUrl, ChannelSecureStorage(channel))

    fun start() {
        app.start(ChannelViewHost)
    }

    /** @throws IllegalArgumentException 메시지가 wire 규칙에 맞지 않을 때. */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    fun send(message: String) {
        channel.receive(message)
    }

    fun stop() {
        app.stop()
    }
}

/** 모든 뷰를 범용 채널 뷰로 만든다(ADR-0027). */
private class ChannelRootDependency(private val channel: WireChannel) : RootDependency {
    override fun makeRootView(): RootViewContract =
        SlotChannelView(channel, "Root", RootViewState.serializer(), RootViewAction.serializer())

    override fun makeLoginView(): LoginViewContract =
        StateChannelView(channel, "Login", LoginViewState.serializer(), LoginViewAction.serializer())

    override fun makeSignupView(): SignupViewContract =
        StateChannelView(channel, "Signup", SignupViewState.serializer(), SignupViewAction.serializer())

    override fun makeTodoView(): TodoViewContract =
        StateChannelView(channel, "Todo", TodoViewState.serializer(), TodoViewAction.serializer())

    override fun makeSettingsView(): SettingsViewContract =
        StateChannelView(channel, "Settings", SettingsViewState.serializer(), SettingsViewAction.serializer())
}
