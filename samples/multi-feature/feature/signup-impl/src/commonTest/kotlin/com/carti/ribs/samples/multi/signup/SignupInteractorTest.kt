package com.carti.ribs.samples.multi.signup

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.samples.multi.auth.domain.SignInResult
import com.carti.ribs.samples.multi.auth.testing.SpySignUpUseCase
import com.carti.ribs.samples.multi.signup.testing.FakeSignupView
import com.carti.ribs.samples.multi.signup.testing.SpySignupListener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SignupInteractorTest {
    private lateinit var dispatcher: TestDispatcher
    private val view = FakeSignupView()
    private val signUp = SpySignUpUseCase()
    private val listener = SpySignupListener()
    private val interactor = SignupInteractor(view, signUp, listener)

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
        assertEquals(SignupViewState(), view.state)
    }

    @Test
    fun acceptedNameNotifiesParent() {
        view.send(SignupViewAction.SignupTapped(" kim "))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(" kim "), signUp.received)
        assertEquals(1, listener.didSignUpCalls)
        assertNull(view.state?.errorMessage)
    }

    @Test
    fun rejectedNameShowsErrorAndStays() {
        signUp.result = SignInResult.InvalidName

        view.send(SignupViewAction.SignupTapped("  "))
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(SignupInteractor.EMPTY_NAME_ERROR, view.state?.errorMessage)
        assertEquals(0, listener.didSignUpCalls)
    }

    @Test
    fun cancelTapNotifiesParent() {
        view.send(SignupViewAction.CancelTapped)

        assertEquals(1, listener.didCancelSignupCalls)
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
