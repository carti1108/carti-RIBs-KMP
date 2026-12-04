package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Component
import com.carti.ribs.Dependency
import com.carti.ribs.LaunchRouter
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.SlotView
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

/** 자식 RIB 화면 하나를 두는 자리. */
@Suppress("EnumEntryName")
enum class RootSlot { content }

/** 루트 뷰 계약(ADR-0027). 플랫폼 뷰나 채널 뷰가 구현한다. */
typealias RootViewContract = SlotView<RootViewState, RootViewAction, RootSlot>

/**
 * 앱 최상단 의존성. 플랫폼이 구현한다(RIBs-iOS의 `AppComponent` 자리).
 * 공유 코드는 플랫폼 뷰를 만들 수 없으므로 자손 RIB의 뷰 생성도 여기까지 올라온다.
 * 각 RIB은 자기 `XxxDependency`에 선언된 것만 보므로, 기능을 모듈로 나눠도 이 인터페이스만 앱 모듈에 남는다.
 */
interface RootDependency : Dependency {
    val authService: AuthService
    fun makeRootView(): RootViewContract
    fun makeLoggedOutView(): LoggedOutViewContract
    fun makeLoggedInView(): LoggedInViewContract
    fun makeTodoListView(): TodoListViewContract
    fun makeTodoDetailView(): TodoDetailViewContract
}

class RootComponent(dependency: RootDependency, override val initialTodos: List<Todo>) :
    Component<RootDependency>(dependency), LoggedOutDependency, LoggedInDependency {
    override val authService: AuthService get() = dependency.authService
    override fun makeLoggedOutView(): LoggedOutViewContract = dependency.makeLoggedOutView()
    override fun makeLoggedInView(): LoggedInViewContract = dependency.makeLoggedInView()
    override fun makeTodoListView(): TodoListViewContract = dependency.makeTodoListView()
    override fun makeTodoDetailView(): TodoDetailViewContract = dependency.makeTodoDetailView()
}

class RootBuilder(dependency: RootDependency, private val initialTodos: List<Todo>) : Builder<RootDependency>(dependency) {
    fun build(): RootRouter {
        val component = RootComponent(dependency, initialTodos)
        val view = dependency.makeRootView()
        return RootRouter(
            interactor = RootInteractor(view),
            view = view,
            loggedOutBuilder = LoggedOutBuilder(component),
            loggedInBuilder = LoggedInBuilder(component),
        )
    }
}

/** 저장 상태: 로그인한 사용자 이름. 되살릴 때 이름이 있으면 로그인 화면을 건너뛴다. */
class RootInteractor(presenter: RootViewContract) :
    PresentableInteractor<RootViewContract>(presenter), LoggedOutListener, LoggedInListener {
    /** Router가 만들어질 때 자신을 넣는다(RIBs-iOS 템플릿과 같음). */
    var router: RootRouter? = null
    private var userName: String? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        presenter.render(RootViewState(userName = null))
        val restoredUser = savedInstanceState?.get(KEY_USER_NAME) as? String
        if (restoredUser != null) didLogin(restoredUser) else router?.routeToLoggedOut()
    }

    override fun onSaveInstanceState(outState: MutableMap<String, Any?>) {
        outState[KEY_USER_NAME] = userName
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: RootViewAction) {
        when (action) {
            RootViewAction.BackPressed -> router?.handleBackPress()
        }
    }

    override fun didLogin(userName: String) {
        this.userName = userName
        presenter.render(RootViewState(userName))
        router?.routeAwayFromLoggedOut()
        router?.routeToLoggedIn(userName)
    }

    override fun didRequestLogout() {
        userName = null
        presenter.render(RootViewState(userName = null))
        router?.routeAwayFromLoggedIn()
        router?.routeToLoggedOut()
    }

    private companion object {
        const val KEY_USER_NAME = "userName"
    }
}

class RootRouter(
    interactor: RootInteractor,
    view: RootViewContract,
    private val loggedOutBuilder: LoggedOutBuilder,
    private val loggedInBuilder: LoggedInBuilder,
) : LaunchRouter<RootInteractor, RootViewContract>(interactor, view) {
    private var loggedOut: LoggedOutRouter? = null
    private var loggedIn: LoggedInRouter? = null

    init {
        interactor.router = this
    }

    /** 자식에게 먼저 맡긴다. 아무도 처리하지 않으면 false라서 플랫폼 기본 동작을 따른다. */
    override fun handleBackPress(): Boolean = loggedIn?.handleBackPress() ?: false

    fun routeToLoggedOut() {
        if (loggedOut != null) return
        val child = loggedOutBuilder.build(interactor)
        attachChild(child)
        viewController.show(child.viewControllable, RootSlot.content)
        loggedOut = child
    }

    fun routeAwayFromLoggedOut() {
        val child = loggedOut ?: return
        detachChild(child)
        viewController.hide(child.viewControllable)
        loggedOut = null
    }

    fun routeToLoggedIn(userName: String) {
        if (loggedIn != null) return
        val child = loggedInBuilder.build(interactor, userName)
        attachChild(child)
        viewController.show(child.viewControllable, RootSlot.content)
        loggedIn = child
    }

    fun routeAwayFromLoggedIn() {
        val child = loggedIn ?: return
        detachChild(child)
        viewController.hide(child.viewControllable)
        loggedIn = null
    }
}
