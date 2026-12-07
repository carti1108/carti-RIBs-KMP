package com.carti.ribs.samples.multi.login

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.samples.multi.auth.domain.SignInResult
import com.carti.ribs.samples.multi.auth.testing.SpySignInUseCase
import com.carti.ribs.samples.multi.login.testing.FakeLoginView
import com.carti.ribs.samples.multi.login.testing.SpyLoginListener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LoginInteractorTest {
    private lateinit var dispatcher: TestDispatcher
    private val view = FakeLoginView()
    private val signIn = SpySignInUseCase()
    private val listener = SpyLoginListener()
    private val interactor = LoginInteractor(view, signIn, listener)

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = TestDispatchers(dispatcher)
        interactor.activate()
    }

    @AfterTest
    fun tearDown() {
        if (interactor.isActive) interactor.deactivate()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun activationRendersEmptyState() {
        assertEquals(LoginViewState(), view.state)
    }

    @Test
    fun acceptedNameNotifiesParent() {
        view.send(LoginViewAction.LoginTapped(" kim "))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(" kim "), signIn.received)
        assertEquals(1, listener.didLoginCalls)
        assertNull(view.state?.errorMessage)
    }

    @Test
    fun rejectedNameShowsErrorAndStays() {
        signIn.result = SignInResult.InvalidName

        view.send(LoginViewAction.LoginTapped("  "))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(LoginInteractor.EMPTY_NAME_ERROR, view.state?.errorMessage)
        assertEquals(0, listener.didLoginCalls)
    }

    @Test
    fun signupTapRequestsSignup() {
        view.send(LoginViewAction.SignupTapped)

        assertEquals(1, listener.didRequestSignupCalls)
    }

    @Test
    fun deactivationStopsListeningToView() {
        interactor.deactivate()

        assertNull(view.actions)
    }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
