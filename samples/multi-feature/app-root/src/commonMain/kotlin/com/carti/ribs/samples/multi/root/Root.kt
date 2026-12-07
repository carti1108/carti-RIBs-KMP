package com.carti.ribs.samples.multi.root

import com.carti.ribs.ActionListener
import com.carti.ribs.LaunchRouter
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.SlotView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.auth.domain.RestoreSessionUseCase
import com.carti.ribs.samples.multi.auth.domain.SignOutUseCase
import com.carti.ribs.samples.multi.login.LoginBuildable
import com.carti.ribs.samples.multi.login.LoginListener
import com.carti.ribs.samples.multi.login.LoginViewFactory
import com.carti.ribs.samples.multi.settings.SettingsBuildable
import com.carti.ribs.samples.multi.settings.SettingsListener
import com.carti.ribs.samples.multi.settings.SettingsViewFactory
import com.carti.ribs.samples.multi.signup.SignupBuildable
import com.carti.ribs.samples.multi.signup.SignupListener
import com.carti.ribs.samples.multi.signup.SignupViewFactory
import com.carti.ribs.samples.multi.todo.TodoBuildable
import com.carti.ribs.samples.multi.todo.TodoListener
import com.carti.ribs.samples.multi.todo.TodoViewFactory
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** 루트 화면 상태. 로그인한 사용자 이름이고, 로그인 전이면 `null`이다. */
@Serializable
data class RootViewState(val userName: String?)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface RootViewAction {
    /** 시스템 뒤로 가기. 트리가 처리하지 않으면 아무 일도 없다. */
    @Serializable
    data object BackPressed : RootViewAction
}

/** 자식 화면 자리. 로그인·가입·할 일은 [main], 설정은 [overlay]에 둔다. 겹쳐 보일지는 플랫폼 뷰가 정한다. */
@Suppress("EnumEntryName")
enum class RootSlot { main, overlay }

/** 루트 뷰 계약(ADR-0027). */
typealias RootViewContract = SlotView<RootViewState, RootViewAction, RootSlot>

/**
 * 앱 최상단 의존성. 플랫폼이 구현한다.
 * 피처마다 뷰 생성 부분(`XxxViewFactory`)을 선언하고, 여기서는 그것들을 합치기만 한다.
 * UseCase는 플랫폼이 아니라 [MultiFeatureApp]이 조립해 넣는다(ADR-0029).
 */
interface RootDependency : LoginViewFactory, SignupViewFactory, TodoViewFactory, SettingsViewFactory {
    fun makeRootView(): RootViewContract
}

/** 루트가 직접 쓰는 Auth UseCase. */
class RootUseCases(
    val restoreSession: RestoreSessionUseCase,
    val signOut: SignOutUseCase,
    val observeCurrentUser: ObserveCurrentUserUseCase,
)

/**
 * 화면 흐름: 로그인 ⇄ 가입 → 할 일 → 설정(할 일 위에 겹침) → 로그아웃 시 로그인.
 * 설정을 닫으면 할 일 화면이 상태를 유지한 채 다시 보인다.
 * 저장한 세션을 읽을 때까지 아무 화면도 붙이지 않고, 사용자가 있으면 바로 할 일로 간다.
 * 로그아웃은 활성 구간 스코프에 띄운다. 순서는 셸 기능이 받은 순서대로 처리한다는 계약에 기댄다.
 */
class RootInteractor(presenter: RootViewContract, private val useCases: RootUseCases) :
    PresentableInteractor<RootViewContract>(presenter), LoginListener, SignupListener, TodoListener, SettingsListener {
    var router: RootRouter? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        coroutineScope.launch {
            useCases.observeCurrentUser.execute().collect { presenter.render(RootViewState(it?.name?.value)) }
        }
        coroutineScope.launch {
            if (useCases.restoreSession.execute() != null) enterTodo() else router?.routeToLogin()
        }
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: RootViewAction) {
        when (action) {
            RootViewAction.BackPressed -> handleBackPress()
        }
    }

    override fun handleBackPress(): Boolean {
        val router = router ?: return false
        return when {
            router.isSettingsAttached -> {
                didCloseSettings()
                true
            }
            router.isSignupAttached -> {
                didCancelSignup()
                true
            }
            else -> false
        }
    }

    override fun didRequestSignup() {
        router?.routeAwayFromLogin()
        router?.routeToSignup()
    }

    override fun didCancelSignup() {
        router?.routeAwayFromSignup()
        router?.routeToLogin()
    }

    override fun didRequestSettings() {
        router?.routeToSettings()
    }

    override fun didCloseSettings() {
        router?.routeAwayFromSettings()
    }

    /** 인증이 거절되면 로그아웃과 같은 경로로 로그인 화면에 돌아간다. */
    override fun didRequireSignIn() = didRequestLogout()

    override fun didRequestLogout() {
        coroutineScope.launch { useCases.signOut.execute() }
        router?.routeAwayFromSettings()
        router?.routeAwayFromTodo()
        router?.routeToLogin()
    }

    override fun didLogin() = enterTodo()

    override fun didSignUp() = enterTodo()

    private fun enterTodo() {
        router?.routeAwayFromLogin()
        router?.routeAwayFromSignup()
        router?.routeToTodo()
    }
}

/** 자식은 `-api`의 Buildable과 [ViewableRouting]으로만 다룬다. 구현 타입을 모른다. */
class RootRouter(
    interactor: RootInteractor,
    view: RootViewContract,
    private val loginBuilder: LoginBuildable,
    private val signupBuilder: SignupBuildable,
    private val todoBuilder: TodoBuildable,
    private val settingsBuilder: SettingsBuildable,
) : LaunchRouter<RootInteractor, RootViewContract>(interactor, view) {
    private var login: ViewableRouting? = null
    private var signup: ViewableRouting? = null
    private var todo: ViewableRouting? = null
    private var settings: ViewableRouting? = null

    val isSignupAttached: Boolean get() = signup != null
    val isSettingsAttached: Boolean get() = settings != null

    init {
        interactor.router = this
    }

    fun routeToLogin() {
        if (login == null) login = attach(loginBuilder.build(interactor))
    }

    fun routeAwayFromLogin() {
        login = detach(login)
    }

    fun routeToSignup() {
        if (signup == null) signup = attach(signupBuilder.build(interactor))
    }

    fun routeAwayFromSignup() {
        signup = detach(signup)
    }

    fun routeToTodo() {
        if (todo == null) todo = attach(todoBuilder.build(interactor))
    }

    fun routeAwayFromTodo() {
        todo = detach(todo)
    }

    /** 할 일 RIB은 [RootSlot.main]에 붙여 둔 채 설정을 [RootSlot.overlay]에 둔다. 닫으면 할 일이 상태를 유지한 채 보인다. */
    fun routeToSettings() {
        if (settings != null) return
        settings = attach(settingsBuilder.build(interactor), RootSlot.overlay)
    }

    fun routeAwayFromSettings() {
        settings = detach(settings)
    }

    private fun attach(child: ViewableRouting, slot: RootSlot = RootSlot.main): ViewableRouting {
        attachChild(child)
        viewController.show(child.viewControllable, slot)
        return child
    }

    private fun detach(child: ViewableRouting?): ViewableRouting? {
        if (child == null) return null
        detachChild(child)
        viewController.hide(child.viewControllable)
        return null
    }
}
