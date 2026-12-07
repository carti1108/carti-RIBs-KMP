package com.carti.ribs.samples.multi.auth.domain

import com.carti.ribs.samples.multi.auth.testing.FakeAuthRepository
import com.carti.ribs.samples.multi.auth.testing.sampleUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthUseCasesTest {
    private val repository = FakeAuthRepository()

    @Test
    fun signInWithValidNameSignsInTrimmedUser() = runTest {
        val result = SignInUseCaseImpl(repository).execute("  민지 ")

        val signedIn = assertIs<SignInResult.SignedIn>(result)
        assertEquals("민지", signedIn.user.name.value)
        assertEquals(signedIn.user, repository.observeCurrentUser().first())
    }

    @Test
    fun signInWithBlankNameIsRejectedWithoutSigningIn() = runTest {
        val result = SignInUseCaseImpl(repository).execute("   ")

        assertEquals(SignInResult.InvalidName, result)
        assertNull(repository.observeCurrentUser().first())
    }

    @Test
    fun signUpFollowsTheSameNameRule() = runTest {
        assertEquals(SignInResult.InvalidName, SignUpUseCaseImpl(repository).execute(""))
        assertIs<SignInResult.SignedIn>(SignUpUseCaseImpl(repository).execute("준호"))
    }

    @Test
    fun signOutClearsCurrentUser() = runTest {
        repository.signIn(sampleUser)

        SignOutUseCaseImpl(repository).execute()

        assertNull(repository.observeCurrentUser().first())
        assertTrue(repository.signedOut)
    }

    @Test
    fun restoreSessionReturnsSavedUser() = runTest {
        repository.saved = sampleUser

        assertEquals(sampleUser, RestoreSessionUseCaseImpl(repository).execute())
        assertEquals(sampleUser, ObserveCurrentUserUseCaseImpl(repository).execute().first())
    }

    @Test
    fun restoreSessionWithoutSavedUserReturnsNull() = runTest {
        assertNull(RestoreSessionUseCaseImpl(repository).execute())
    }
}
