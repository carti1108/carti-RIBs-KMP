package com.carti.ribs.samples.multi.auth.domain

import kotlinx.coroutines.flow.Flow

/** 현재 사용자의 진실의 원천. 구현은 auth-data에 있다. */
interface AuthRepository {
    /** 현재 사용자. 구독하면 지금 값을 먼저 받고, 바뀔 때마다 다시 받는다. 로그아웃 상태는 null. */
    fun observeCurrentUser(): Flow<User?>

    /** 저장해 둔 세션을 읽어 현재 사용자로 삼는다. 없거나 읽지 못하면 null이고 현재 사용자도 null이다. */
    suspend fun restore(): User?

    /** [user]를 현재 사용자로 삼고 다음 실행을 위해 저장한다. */
    suspend fun signIn(user: User)

    /** 현재 사용자를 비우고 저장한 세션을 지운다. */
    suspend fun signOut()
}
