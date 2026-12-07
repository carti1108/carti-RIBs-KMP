package com.carti.ribs.samples.multi.auth.data

import com.carti.ribs.samples.multi.auth.testing.FakeAuthLocalDataSource
import com.carti.ribs.samples.multi.auth.testing.sampleUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AuthRepositoryImplTest {
    private val local = FakeAuthLocalDataSource()
    private val repository = AuthRepositoryImpl(local)

    @Test
    fun startsSignedOut() = runTest {
        assertNull(repository.observeCurrentUser().first())
    }

    @Test
    fun signInSetsCurrentUserAndSavesName() = runTest {
        repository.signIn(sampleUser)

        assertEquals(sampleUser, repository.observeCurrentUser().first())
        assertEquals(sampleUser.name.value, local.savedName)
    }

    @Test
    fun signOutClearsCurrentUserAndSavedName() = runTest {
        repository.signIn(sampleUser)

        repository.signOut()

        assertNull(repository.observeCurrentUser().first())
        assertNull(local.savedName)
    }

    @Test
    fun restoreUsesSavedName() = runTest {
        local.savedName = sampleUser.name.value

        assertEquals(sampleUser, repository.restore())
        assertEquals(sampleUser, repository.observeCurrentUser().first())
    }

    @Test
    fun restoreIgnoresBlankSavedName() = runTest {
        local.savedName = "  "

        assertNull(repository.restore())
        assertNull(repository.observeCurrentUser().first())
    }
}
