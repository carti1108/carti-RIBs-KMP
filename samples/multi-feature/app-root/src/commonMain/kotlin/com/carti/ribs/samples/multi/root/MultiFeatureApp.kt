package com.carti.ribs.samples.multi.root

import com.carti.ribs.Component
import com.carti.ribs.ViewHost
import com.carti.ribs.samples.multi.auth.data.AuthRepositoryImpl
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCaseImpl
import com.carti.ribs.samples.multi.auth.domain.RestoreSessionUseCaseImpl
import com.carti.ribs.samples.multi.auth.domain.SignInUseCase
import com.carti.ribs.samples.multi.auth.domain.SignInUseCaseImpl
import com.carti.ribs.samples.multi.auth.domain.SignOutUseCaseImpl
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCase
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCaseImpl
import com.carti.ribs.samples.multi.auth.infrastructure.InMemoryAuthLocalDataSource
import com.carti.ribs.samples.multi.auth.infrastructure.SecureStorageAuthLocalDataSource
import com.carti.ribs.samples.multi.login.LoginBuilder
import com.carti.ribs.samples.multi.login.LoginDependency
import com.carti.ribs.samples.multi.login.LoginViewFactory
import com.carti.ribs.samples.multi.network.KtorHttpTransport
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.settings.SettingsBuilder
import com.carti.ribs.samples.multi.settings.SettingsDependency
import com.carti.ribs.samples.multi.settings.SettingsViewFactory
import com.carti.ribs.samples.multi.signup.SignupBuilder
import com.carti.ribs.samples.multi.signup.SignupDependency
import com.carti.ribs.samples.multi.signup.SignupViewFactory
import com.carti.ribs.samples.multi.todo.TodoBuilder
import com.carti.ribs.samples.multi.todo.TodoDependency
import com.carti.ribs.samples.multi.todo.TodoUseCases
import com.carti.ribs.samples.multi.todo.TodoViewFactory
import com.carti.ribs.samples.multi.todo.data.TodoRemoteDataSource
import com.carti.ribs.samples.multi.todo.data.TodoRepositoryImpl
import com.carti.ribs.samples.multi.todo.domain.AddTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.LoadTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.ObserveTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.ToggleTodoUseCaseImpl
import com.carti.ribs.samples.multi.todo.infrastructure.SampleTodoServer
import com.carti.ribs.samples.multi.todo.infrastructure.TodoRemoteDataSourceImpl

/**
 * 플랫폼 진입점이자 Composition Root(ADR-0029). 플랫폼이 구현한 [RootDependency]를 받아 루트 RIB을 만든다.
 * 피처 impl의 Builder와 Core의 Data·Infrastructure 구현을 아는 곳은 여기뿐이다. 루트 Router는 `-api`의 Buildable만 본다.
 * 원격 저장소를 주지 않으면 [SampleTodoServer]를 쓴다(ADR-0012). 서버 주소를 주면 Ktor로 실제 요청을 보낸다(ADR-0013).
 * 보안 저장소 셸 기능을 주면 로그인한 이름을 저장해 다음 실행에서 로그인을 건너뛴다(ADR-0017). 주지 않으면 저장하지 않는다.
 * 생명주기 호출은 메인 스레드에서 한다(ADR-0005).
 */
class MultiFeatureApp(
    dependency: RootDependency,
    todoRemote: TodoRemoteDataSource,
    sessionStorage: SecureStorage? = null,
) {
    constructor(dependency: RootDependency) : this(dependency, sampleRemote())

    /** [todoBaseUrl] 아래 `/todos`로 실제 요청을 보낸다. 끝에 `/`를 붙이지 않는다. */
    constructor(dependency: RootDependency, todoBaseUrl: String) : this(dependency, remote(todoBaseUrl))

    /** [todoBaseUrl]이 null이면 샘플 서버를 쓴다. Android·웹은 셸 구현을, iOS 채널 앱은 `ChannelSecureStorage`를 넘긴다. */
    constructor(dependency: RootDependency, todoBaseUrl: String?, sessionStorage: SecureStorage) : this(
        dependency,
        todoBaseUrl?.let(::remote) ?: sampleRemote(),
        sessionStorage,
    )

    private val router: RootRouter = run {
        val authRepository = AuthRepositoryImpl(
            sessionStorage?.let(::SecureStorageAuthLocalDataSource) ?: InMemoryAuthLocalDataSource(),
        )
        val component = RootComponent(dependency, authRepository, todoRemote)
        val view = dependency.makeRootView()
        val useCases = RootUseCases(
            restoreSession = RestoreSessionUseCaseImpl(authRepository),
            signOut = SignOutUseCaseImpl(authRepository),
            observeCurrentUser = component.observeCurrentUserUseCase,
        )
        RootRouter(
            interactor = RootInteractor(view, useCases),
            view = view,
            loginBuilder = LoginBuilder(component),
            signupBuilder = SignupBuilder(component),
            todoBuilder = TodoBuilder(component),
            settingsBuilder = SettingsBuilder(component),
        )
    }

    fun start(host: ViewHost<RootViewContract>) {
        router.launch(host)
    }

    /** 시스템 뒤로 가기. 트리가 처리하면 true, 아니면 플랫폼 기본 동작을 따른다. */
    fun handleBackPress(): Boolean = router.handleBackPress()

    fun stop() {
        router.shutdown()
    }
}

/**
 * 뷰 생성은 플랫폼 구현에 위임하고, UseCase는 여기서 만든다.
 * Auth Repository는 앱 수명 동안 하나다. Todo Repository는 할 일 RIB을 붙일 때마다 새로 만들어 목록 캐시가 RIB과 함께 사라진다.
 */
private class RootComponent(
    dependency: RootDependency,
    authRepository: AuthRepositoryImpl,
    private val todoRemote: TodoRemoteDataSource,
) : Component<RootDependency>(dependency),
    LoginViewFactory by dependency,
    SignupViewFactory by dependency,
    TodoViewFactory by dependency,
    SettingsViewFactory by dependency,
    LoginDependency,
    SignupDependency,
    TodoDependency,
    SettingsDependency {
    override val signInUseCase: SignInUseCase = SignInUseCaseImpl(authRepository)
    override val signUpUseCase: SignUpUseCase = SignUpUseCaseImpl(authRepository)
    override val observeCurrentUserUseCase: ObserveCurrentUserUseCase = ObserveCurrentUserUseCaseImpl(authRepository)

    override fun makeTodoUseCases(): TodoUseCases {
        val repository = TodoRepositoryImpl(todoRemote)
        return TodoUseCases(
            load = LoadTodosUseCaseImpl(repository),
            observe = ObserveTodosUseCaseImpl(repository),
            toggle = ToggleTodoUseCaseImpl(repository),
            add = AddTodosUseCaseImpl(repository),
        )
    }
}

private fun sampleRemote(): TodoRemoteDataSource = TodoRemoteDataSourceImpl(SampleTodoServer(), SampleTodoServer.BASE_URL)

private fun remote(todoBaseUrl: String): TodoRemoteDataSource = TodoRemoteDataSourceImpl(KtorHttpTransport(), todoBaseUrl)
