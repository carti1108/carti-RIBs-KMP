package com.carti.ribs.samples.multi.settings

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.samples.multi.auth.domain.User
import com.carti.ribs.samples.multi.auth.domain.UserName
import com.carti.ribs.samples.multi.auth.testing.StubObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.settings.testing.FakeSettingsView
import com.carti.ribs.samples.multi.settings.testing.SpySettingsListener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsInteractorTest {
    private lateinit var dispatcher: TestDispatcher
    private val view = FakeSettingsView()
    private val currentUser = StubObserveCurrentUserUseCase()
    private val listener = SpySettingsListener()
    private val interactor = SettingsInteractor(view, currentUser, listener)

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = TestDispatchers(dispatcher)
        interactor.activate()
        dispatcher.scheduler.advanceUntilIdle()
    }

    @AfterTest
    fun tearDown() {
        interactor.deactivate()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun rendersCurrentUserName() {
        assertEquals(SettingsViewState("kim"), view.state)
    }

    @Test
    fun rendersAgainWhenUserChanges() {
        currentUser.current.value = User(checkNotNull(UserName.of("lee")))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(SettingsViewState("lee"), view.state)
    }

    @Test
    fun signedOutUserIsNotRendered() {
        val renders = view.renderCount

        currentUser.current.value = null
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(renders, view.renderCount)
    }

    @Test
    fun logoutAndCloseNotifyParent() {
        view.send(SettingsViewAction.LogoutTapped)
        view.send(SettingsViewAction.CloseTapped)

        assertEquals(1, listener.didRequestLogoutCalls)
        assertEquals(1, listener.didCloseSettingsCalls)
    }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
