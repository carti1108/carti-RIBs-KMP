package com.carti.ribs.samples.multi.auth.domain

import kotlinx.coroutines.flow.Flow

/** 로그인·가입 결과. */
sealed interface SignInResult {
    data class SignedIn(val user: User) : SignInResult

    /** 이름이 비어 있다([UserName.of]). */
    data object InvalidName : SignInResult
}

/** 로그인 화면의 "로그인". */
interface SignInUseCase {
    suspend fun execute(rawName: String): SignInResult
}

/** 가입 화면의 "가입". 샘플 서버가 없어 로그인과 같은 규칙으로 현재 사용자를 정한다. */
interface SignUpUseCase {
    suspend fun execute(rawName: String): SignInResult
}

/** 설정 화면의 "로그아웃", 인증 거절 뒤 다시 로그인하기. */
interface SignOutUseCase {
    suspend fun execute()
}

/** 앱 시작 때 저장한 세션으로 로그인을 건너뛴다. */
interface RestoreSessionUseCase {
    suspend fun execute(): User?
}

/** 현재 사용자를 보여 주는 화면이 구독한다. */
interface ObserveCurrentUserUseCase {
    fun execute(): Flow<User?>
}

class SignInUseCaseImpl(private val repository: AuthRepository) : SignInUseCase {
    override suspend fun execute(rawName: String): SignInResult = signInWithName(repository, rawName)
}

class SignUpUseCaseImpl(private val repository: AuthRepository) : SignUpUseCase {
    override suspend fun execute(rawName: String): SignInResult = signInWithName(repository, rawName)
}

class SignOutUseCaseImpl(private val repository: AuthRepository) : SignOutUseCase {
    override suspend fun execute() {
        repository.signOut()
    }
}

class RestoreSessionUseCaseImpl(private val repository: AuthRepository) : RestoreSessionUseCase {
    override suspend fun execute(): User? = repository.restore()
}

class ObserveCurrentUserUseCaseImpl(private val repository: AuthRepository) : ObserveCurrentUserUseCase {
    override fun execute(): Flow<User?> = repository.observeCurrentUser()
}

private suspend fun signInWithName(repository: AuthRepository, rawName: String): SignInResult {
    val name = UserName.of(rawName) ?: return SignInResult.InvalidName
    val user = User(name)
    repository.signIn(user)
    return SignInResult.SignedIn(user)
}
