package com.carti.ribs.samples.multi.auth.data

import com.carti.ribs.samples.multi.auth.domain.AuthRepository
import com.carti.ribs.samples.multi.auth.domain.User
import com.carti.ribs.samples.multi.auth.domain.UserName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 다음 실행을 위해 세션을 두는 곳. 구현은 auth-infrastructure에 있다(Infrastructure → Data).
 * 샘플은 토큰을 발급하지 않아 이름만 둔다. 실제 앱은 같은 자리에 토큰을 둔다(ADR-0015).
 */
interface AuthLocalDataSource {
    /** 저장한 이름. 없거나, 접근이 거절됐거나, 읽지 못하면 null이다. */
    suspend fun readUserName(): String?

    /** 이름을 저장한다. 실패해도 던지지 않는다. */
    suspend fun writeUserName(name: String)

    /** 저장한 이름을 지운다. 실패해도 던지지 않는다. */
    suspend fun clear()
}

/** 현재 사용자를 메모리에 두고, 바뀔 때 [AuthLocalDataSource]에 저장한다. 수명은 인스턴스를 만든 곳을 따른다. */
class AuthRepositoryImpl(private val local: AuthLocalDataSource) : AuthRepository {
    private val currentUser = MutableStateFlow<User?>(null)

    override fun observeCurrentUser(): Flow<User?> = currentUser.asStateFlow()

    override suspend fun restore(): User? {
        val user = local.readUserName()?.let(UserName::of)?.let(::User)
        currentUser.value = user
        return user
    }

    override suspend fun signIn(user: User) {
        currentUser.value = user
        local.writeUserName(user.name.value)
    }

    override suspend fun signOut() {
        currentUser.value = null
        local.clear()
    }
}
