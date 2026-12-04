package com.carti.ribs.samples.multi.root

import com.carti.ribs.ActionListener
import com.carti.ribs.Component
import com.carti.ribs.LaunchRouter
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.SlotView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.login.LoginBuildable
import com.carti.ribs.samples.multi.login.LoginDependency
import com.carti.ribs.samples.multi.login.LoginListener
import com.carti.ribs.samples.multi.settings.SettingsBuildable
import com.carti.ribs.samples.multi.settings.SettingsDependency
import com.carti.ribs.samples.multi.settings.SettingsListener
import com.carti.ribs.samples.multi.signup.SignupBuildable
import com.carti.ribs.samples.multi.signup.SignupDependency
import com.carti.ribs.samples.multi.signup.SignupListener
import com.carti.ribs.samples.multi.todo.TodoBuildable
import com.carti.ribs.samples.multi.todo.TodoDependency
import com.carti.ribs.samples.multi.todo.TodoListener
import com.carti.ribs.samples.multi.todo.TodoRepository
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

/** 루트 뷰 계약(ADR-0027). 피처 데모(LoginDemoApp)도 같은 계약을 쓴다. */
typealias RootViewContract = SlotView<RootViewState, RootViewAction, RootSlot>

/**
 * 앱 최상단 의존성. 플랫폼이 구현한다.
 * 피처마다 자기 `XxxDependency`(뷰 생성 함수)를 선언하고, 여기서는 그것들을 합치기만 한다.
 * 할 일 피처는 저장소도 필요한데, 저장소는 플랫폼이 아니라 [RootComponent]가 넣으므로 뷰 부분([TodoViewFactory])만 받는다.
 */
interface RootDependency : LoginDependency, SignupDependency, TodoViewFactory, SettingsDependency {
    fun makeRootView(): RootViewContract
}

/** 뷰 생성은 플랫폼 구현에 위임하고, 저장소는 조립하는 쪽에서 받는다. */
class RootComponent(dependency: RootDependency, override val todoRepository: TodoRepository) :
    Component<RootDependency>(dependency),
    LoginDependency by dependency,
    SignupDependency by dependency,
    TodoViewFactory by dependency,
    TodoDependency,
    SettingsDependency by dependency

/**
 * 화면 흐름: 로그인 ⇄ 가입 → 할 일 → 설정(할 일 위에 겹침) → 로그아웃 시 로그인.
 * 설정을 닫으면 할 일 화면이 상태를 유지한 채 다시 보인다.
 * [session]이 있으면 저장한 이름을 읽을 때까지 아무 화면도 붙이지 않고, 이름이 있으면 바로 할 일로 간다.
 * 저장·삭제는 활성 구간 스코프에 띄운다. 순서는 셸 기능이 받은 순서대로 처리한다는 계약에 기댄다.
 */
class RootInteractor(presenter: RootViewContract, private val session: SavedSession? = null) :
    PresentableInteractor<RootViewContract>(presenter), LoginListener, SignupListener, TodoListener, SettingsListener {
    var router: RootRouter? = null
    private var userName: String? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        presenter.render(RootViewState(userName))
        val session = session
        if (session == null) {
            router?.routeToLogin()
            return
        }
        coroutineScope.launch {
            val saved = session.restore()
            if (saved != null) enterTodo(saved) else router?.routeToLogin()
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
        val name = userName ?: return
        router?.routeToSettings(name)
    }

    override fun didCloseSettings() {
        router?.routeAwayFromSettings()
    }

    /** 인증이 거절되면 로그아웃과 같은 경로로 로그인 화면에 돌아간다. */
    override fun didRequireSignIn() = didRequestLogout()

    override fun didRequestLogout() {
        userName = null
        presenter.render(RootViewState(userName = null))
        session?.let { coroutineScope.launch { it.clear() } }
        router?.routeAwayFromSettings()
        router?.routeAwayFromTodo()
        router?.routeToLogin()
    }

    override fun didLogin(userName: String) {
        enterTodo(userName)
        save(userName)
    }

    override fun didSignUp(userName: String) {
        enterTodo(userName)
        save(userName)
    }

    private fun save(userName: String) {
        session?.let { coroutineScope.launch { it.save(userName) } }
    }

    private fun enterTodo(userName: String) {
        this.userName = userName
        presenter.render(RootViewState(userName))
        router?.routeAwayFromLogin()
        router?.routeAwayFromSignup()
        router?.routeToTodo(userName)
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

    fun routeToTodo(userName: String) {
        if (todo == null) todo = attach(todoBuilder.build(interactor, userName))
    }

    fun routeAwayFromTodo() {
        todo = detach(todo)
    }

    /** 할 일 RIB은 [RootSlot.main]에 붙여 둔 채 설정을 [RootSlot.overlay]에 둔다. 닫으면 할 일이 상태를 유지한 채 보인다. */
    fun routeToSettings(userName: String) {
        if (settings != null) return
        settings = attach(settingsBuilder.build(interactor, userName), RootSlot.overlay)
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
