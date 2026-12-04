package com.carti.ribs.samples.login.channel

import com.carti.ribs.channel.ChannelViewHost
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.samples.login.AuthService
import com.carti.ribs.samples.login.DelayedAuthService
import com.carti.ribs.samples.login.LoggedInViewContract
import com.carti.ribs.samples.login.LoggedOutViewContract
import com.carti.ribs.samples.login.LoginApp
import com.carti.ribs.samples.login.RootDependency
import com.carti.ribs.samples.login.RootViewControllable
import com.carti.ribs.samples.login.TodoDetailViewContract
import com.carti.ribs.samples.login.TodoListViewContract

/**
 * 채널로 그리는 로그인 샘플의 진입점(ADR-0021). 셸은 이 클래스만 본다.
 *
 * - 코어 → 셸: 생성자에 넘긴 [onMessage]가 wire 메시지(JSON 문자열)를 받는다.
 * - 셸 → 코어: [send]로 셸의 메시지를 넘긴다.
 * - [start]·[stop]으로 RIB 트리를 시작하고 끝낸다. 모두 메인 스레드에서 부른다(ADR-0005).
 */
class LoginChannelApp(authDelayMillis: Long = DEFAULT_AUTH_DELAY_MILLIS, onMessage: (String) -> Unit) {
    private val channel = WireChannel(onMessage)
    private val app: LoginApp = LoginApp(ChannelRootDependency(channel, DelayedAuthService(authDelayMillis)) { handleBackPress() })

    fun start() {
        app.start(ChannelViewHost)
    }

    /**
     * 셸에서 온 메시지 하나. 액션을 처리하는 동안(셸이 [onMessage] 안에서) 부르면 안 된다.
     * @throws IllegalArgumentException 메시지가 wire 규칙에 맞지 않을 때.
     */
    @Throws(IllegalArgumentException::class, IllegalStateException::class)
    fun send(message: String) {
        channel.receive(message)
    }

    fun stop() {
        app.stop()
    }

    private fun handleBackPress(): Boolean = app.handleBackPress()

    companion object {
        /** 샘플 로그인 지연. 이름이 `fail`이면 실패한다. */
        const val DEFAULT_AUTH_DELAY_MILLIS: Long = 800
    }
}

private class ChannelRootDependency(
    private val channel: WireChannel,
    override val authService: AuthService,
    private val onBackPressed: () -> Boolean,
) : RootDependency {
    override fun makeRootView(): RootViewControllable = RootChannelView(channel, onBackPressed)

    override fun makeLoggedOutView(): LoggedOutViewContract = LoggedOutChannelView(channel)

    override fun makeLoggedInView(): LoggedInViewContract = LoggedInChannelView(channel)

    override fun makeTodoListView(): TodoListViewContract = TodoListChannelView(channel)

    override fun makeTodoDetailView(): TodoDetailViewContract = TodoDetailChannelView(channel)
}
