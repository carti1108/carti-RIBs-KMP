package com.carti.ribs.samples.multi.example

import com.carti.ribs.Interactor
import com.carti.ribs.LaunchRouter
import com.carti.ribs.ViewControllable
import com.carti.ribs.ViewHost
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.auth.domain.SignInUseCase
import com.carti.ribs.samples.multi.auth.domain.SignInUseCaseImpl
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCase
import com.carti.ribs.samples.multi.auth.domain.SignUpUseCaseImpl
import com.carti.ribs.samples.multi.auth.testing.FakeAuthRepository
import com.carti.ribs.samples.multi.auth.testing.StubObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.login.LoginBuilder
import com.carti.ribs.samples.multi.login.LoginDependency
import com.carti.ribs.samples.multi.login.LoginViewFactory
import com.carti.ribs.samples.multi.login.testing.SpyLoginListener
import com.carti.ribs.samples.multi.settings.SettingsBuilder
import com.carti.ribs.samples.multi.settings.SettingsDependency
import com.carti.ribs.samples.multi.settings.SettingsViewFactory
import com.carti.ribs.samples.multi.settings.testing.SpySettingsListener
import com.carti.ribs.samples.multi.signup.SignupBuilder
import com.carti.ribs.samples.multi.signup.SignupDependency
import com.carti.ribs.samples.multi.signup.SignupViewFactory
import com.carti.ribs.samples.multi.signup.testing.SpySignupListener
import com.carti.ribs.samples.multi.todo.TodoBuilder
import com.carti.ribs.samples.multi.todo.TodoDependency
import com.carti.ribs.samples.multi.todo.TodoUseCases
import com.carti.ribs.samples.multi.todo.TodoViewFactory
import com.carti.ribs.samples.multi.todo.domain.AddTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.LoadTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.ObserveTodosUseCaseImpl
import com.carti.ribs.samples.multi.todo.domain.ToggleTodoUseCaseImpl
import com.carti.ribs.samples.multi.todo.testing.FakeTodoRepository
import com.carti.ribs.samples.multi.todo.testing.SpyTodoListener

/** Example로 띄울 수 있는 화면. 이름은 웹의 `?example=` 값과 같다. */
@Suppress("EnumEntryName")
enum class ExampleScreen { login, signup, todo, settings }

/** 플랫폼이 구현한다. 화면 하나의 뷰를 만든다. 앱의 `RootDependency`와 같은 함수 이름이다. */
interface ExampleViewFactory : LoginViewFactory, SignupViewFactory, TodoViewFactory, SettingsViewFactory

/** 화면 하나를 담는 자리. 플랫폼이 구현한다. */
interface ExampleHostView : ViewControllable {
    fun show(child: ViewControllable)

    fun hide(child: ViewControllable)
}

/**
 * [screen] 하나만 붙인 RIB 트리. 실제 화면 Builder·Interactor를 쓰고, UseCase는 Domain UseCaseImpl과 Core Testing 대역으로 채운다.
 * 네트워크와 저장소 없이 돈다. 부모로 가는 알림(로그인 완료, 설정 열기 등)은 Spy가 받고 화면은 바뀌지 않는다.
 */
class ScreenExample(screen: ExampleScreen, views: ExampleViewFactory, hostView: ExampleHostView) {
    private val router = ExampleRouter(hostView) { build(screen, ExampleComponent(views)) }

    fun start(host: ViewHost<ExampleHostView>) {
        router.launch(host)
    }

    /** 트리를 내리고 자리에서 화면을 뗀다. */
    fun stop() {
        router.shutdown()
        router.hideChild()
    }

    private fun build(screen: ExampleScreen, component: ExampleComponent): ViewableRouting = when (screen) {
        ExampleScreen.login -> LoginBuilder(component).build(SpyLoginListener())
        ExampleScreen.signup -> SignupBuilder(component).build(SpySignupListener())
        ExampleScreen.todo -> TodoBuilder(component).build(SpyTodoListener())
        ExampleScreen.settings -> SettingsBuilder(component).build(SpySettingsListener())
    }
}

/** 고정 자식 하나를 [didLoad]에서 붙이고 보인다. */
private class ExampleRouter(
    hostView: ExampleHostView,
    private val buildChild: () -> ViewableRouting,
) : LaunchRouter<Interactor, ExampleHostView>(Interactor(), hostView) {
    private var child: ViewableRouting? = null

    override fun didLoad() {
        val built = buildChild()
        attachChild(built)
        viewController.show(built.viewControllable)
        child = built
    }

    fun hideChild() {
        child?.let { viewController.hide(it.viewControllable) }
        child = null
    }
}

private class ExampleComponent(views: ExampleViewFactory) :
    LoginViewFactory by views,
    SignupViewFactory by views,
    TodoViewFactory by views,
    SettingsViewFactory by views,
    LoginDependency,
    SignupDependency,
    TodoDependency,
    SettingsDependency {
    private val authRepository = FakeAuthRepository()
    override val signInUseCase: SignInUseCase = SignInUseCaseImpl(authRepository)
    override val signUpUseCase: SignUpUseCase = SignUpUseCaseImpl(authRepository)
    override val observeCurrentUserUseCase: ObserveCurrentUserUseCase = StubObserveCurrentUserUseCase()

    override fun makeTodoUseCases(): TodoUseCases {
        val repository = FakeTodoRepository()
        return TodoUseCases(
            load = LoadTodosUseCaseImpl(repository),
            observe = ObserveTodosUseCaseImpl(repository),
            toggle = ToggleTodoUseCaseImpl(repository),
            add = AddTodosUseCaseImpl(repository),
        )
    }
}
