package com.carti.ribs.samples.multi.auth.testing

import com.carti.ribs.samples.multi.auth.data.AuthLocalDataSource
import com.carti.ribs.samples.multi.auth.domain.AuthRepository
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.auth.domain.RestoreSessionUseCase
import com.carti.ribs.samples.multi.auth.domain.SignInResult
import com.carti.ribs.samples.multi.auth.domain.SignInUseCase
import com.carti.ribs.samples.multi.auth.domain.SignOutUseCase
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCase
import com.carti.ribs.samples.multi.auth.domain.User
import com.carti.ribs.samples.multi.auth.domain.UserName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 샘플 사용자 "kim". */
val sampleUser: User = User(checkNotNull(UserName.of("kim")))

/** 메모리에서 동작하는 [AuthRepository]. [saved]는 [restore]가 돌려줄 세션이다. */
class FakeAuthRepository(var saved: User? = null) : AuthRepository {
    private val currentUser = MutableStateFlow<User?>(null)

    /** [signOut]이 불렸는지. */
    var signedOut: Boolean = false
        private set

    override fun observeCurrentUser(): Flow<User?> = currentUser.asStateFlow()

    override suspend fun restore(): User? {
        currentUser.value = saved
        return saved
    }

    override suspend fun signIn(user: User) {
        currentUser.value = user
        saved = user
    }

    override suspend fun signOut() {
        currentUser.value = null
        saved = null
        signedOut = true
    }
}

/** 메모리에 이름 하나를 두는 [AuthLocalDataSource]. */
class FakeAuthLocalDataSource(var savedName: String? = null) : AuthLocalDataSource {
    override suspend fun readUserName(): String? = savedName

    override suspend fun writeUserName(name: String) {
        savedName = name
    }

    override suspend fun clear() {
        savedName = null
    }
}

/** 정해 둔 [result]를 돌려주고 받은 이름을 [received]에 쌓는다. */
class SpySignInUseCase(var result: SignInResult = SignInResult.SignedIn(sampleUser)) : SignInUseCase {
    val received = mutableListOf<String>()

    override suspend fun execute(rawName: String): SignInResult {
        received += rawName
        return result
    }
}

/** 정해 둔 [result]를 돌려주고 받은 이름을 [received]에 쌓는다. */
class SpySignUpUseCase(var result: SignInResult = SignInResult.SignedIn(sampleUser)) : SignUpUseCase {
    val received = mutableListOf<String>()

    override suspend fun execute(rawName: String): SignInResult {
        received += rawName
        return result
    }
}

/** 불린 횟수를 센다. */
class SpySignOutUseCase : SignOutUseCase {
    var calls: Int = 0
        private set

    override suspend fun execute() {
        calls += 1
    }
}

/** 정해 둔 [user]를 돌려준다. */
class StubRestoreSessionUseCase(var user: User? = null) : RestoreSessionUseCase {
    override suspend fun execute(): User? = user
}

/** [current]를 바꾸면 구독자가 받는다. */
class StubObserveCurrentUserUseCase(initial: User? = sampleUser) : ObserveCurrentUserUseCase {
    val current: MutableStateFlow<User?> = MutableStateFlow(initial)

    override fun execute(): Flow<User?> = current.asStateFlow()
}
