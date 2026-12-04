@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.login

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.Component
import com.carti.ribs.Dependency
import com.carti.ribs.InteractorScope
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.SlotView
import com.carti.ribs.ViewableRouter
import com.carti.ribs.Worker
import com.carti.ribs.checkMainThread
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/** 머리말 상태 한 벌. 세션 시간은 Swift·JS에서 다루기 쉽게 Int로 둔다. 웹은 이 타입을 그대로 쓴다. */
@JsExport
@Serializable
data class LoggedInViewState(val userName: String, val sessionSeconds: Int)

/** 뷰 → 공유 코드: 사용자 입력(ADR-0027). */
@Serializable
sealed interface LoggedInViewAction {
    @Serializable
    data object LogoutTapped : LoggedInViewAction
}

/** 자식 화면 자리. 목록은 [list], 상세는 [detail]에 둔다. 상세를 목록 위에 겹칠지는 플랫폼 뷰가 정한다. */
@Suppress("EnumEntryName")
enum class LoggedInSlot { list, detail }

/** 뷰 계약(ADR-0027). 플랫폼 뷰나 채널 뷰가 구현한다. 메인 스레드에서만 불린다(ADR-0007). */
typealias LoggedInViewContract = SlotView<LoggedInViewState, LoggedInViewAction, LoggedInSlot>

/** 자식(목록·상세)의 뷰는 이 RIB이 만들 수 없으므로 부모에게서 받아 넘긴다. */
interface LoggedInDependency : Dependency {
    /** 로그인할 때 만드는 [TodoStore]의 처음 목록. */
    val initialTodos: List<Todo>
    fun makeLoggedInView(): LoggedInViewContract
    fun makeTodoListView(): TodoListViewContract
    fun makeTodoDetailView(): TodoDetailViewContract
}

interface LoggedInListener {
    fun didRequestLogout()
}

/** 목록과 상세가 같은 [TodoStore]를 쓰도록 여기서 한 번만 만든다. */
class LoggedInComponent(dependency: LoggedInDependency) :
    Component<LoggedInDependency>(dependency), TodoListDependency, TodoDetailDependency {
    override fun makeTodoListView(): TodoListViewContract = dependency.makeTodoListView()
    override fun makeTodoDetailView(): TodoDetailViewContract = dependency.makeTodoDetailView()
    override val todoStore: TodoStore by shared { TodoStore(dependency.initialTodos) }
}

class LoggedInBuilder(dependency: LoggedInDependency) : Builder<LoggedInDependency>(dependency) {
    fun build(listener: LoggedInListener, userName: String): LoggedInRouter {
        val component = LoggedInComponent(dependency)
        val view = dependency.makeLoggedInView()
        val interactor = LoggedInInteractor(view, userName, component.todoStore, listener, SessionTimerWorker())
        return LoggedInRouter(interactor, view, TodoListBuilder(component), TodoDetailBuilder(component))
    }
}

/**
 * 목록은 `list`, 상세는 `detail` 슬롯에 둔다. 뒤로 가기는 열린 상세를 닫고, 닫을 것이 없으면 false를 돌려준다.
 * 저장 상태: 완료한 할 일과 열려 있던 상세 id.
 */
class LoggedInInteractor(
    presenter: LoggedInViewContract,
    private val userName: String,
    private val todoStore: TodoStore,
    private val listener: LoggedInListener,
    private val sessionTimer: SessionTimerWorker,
) : PresentableInteractor<LoggedInViewContract>(presenter), TodoListListener, TodoDetailListener {

    /** Router가 만들어질 때 자신을 넣는다(RIBs-iOS 템플릿과 같음). */
    var router: LoggedInRouter? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        render(LoggedInViewState(userName, sessionSeconds = 0))
        (savedInstanceState?.get(KEY_DONE_IDS) as? List<*>)?.filterIsInstance<Long>()?.let(todoStore::restoreDone)
        router?.routeToList()
        (savedInstanceState?.get(KEY_OPEN_DETAIL_ID) as? Long)?.let { router?.routeToDetail(it) }
        sessionTimer.start(this)
        coroutineScope.launch {
            sessionTimer.seconds.collect { render(LoggedInViewState(userName, it)) }
        }
    }

    override fun willResignActive() {
        presenter.actions = null
        sessionTimer.stop()
    }

    override fun onSaveInstanceState(outState: MutableMap<String, Any?>) {
        outState[KEY_DONE_IDS] = todoStore.doneIds
        outState[KEY_OPEN_DETAIL_ID] = router?.openDetailId
    }

    override fun handleBackPress(): Boolean {
        val router = router ?: return false
        if (router.openDetailId == null) return false
        router.routeAwayFromDetail()
        return true
    }

    private fun handle(action: LoggedInViewAction) {
        when (action) {
            LoggedInViewAction.LogoutTapped -> listener.didRequestLogout()
        }
    }

    override fun didSelectTodo(id: Long) {
        router?.routeToDetail(id)
    }

    override fun didRequestCloseDetail() {
        router?.routeAwayFromDetail()
    }

    private fun render(state: LoggedInViewState) {
        checkMainThread("LoggedInViewContract.render")
        presenter.render(state)
    }

    private companion object {
        const val KEY_DONE_IDS = "doneIds"
        const val KEY_OPEN_DETAIL_ID = "openDetailId"
    }
}

class LoggedInRouter(
    interactor: LoggedInInteractor,
    view: LoggedInViewContract,
    private val listBuilder: TodoListBuilder,
    private val detailBuilder: TodoDetailBuilder,
) : ViewableRouter<LoggedInInteractor, LoggedInViewContract>(interactor, view) {
    private var list: TodoListRouter? = null
    private var detail: TodoDetailRouter? = null

    init {
        interactor.router = this
    }

    val openDetailId: Long? get() = detail?.todoId

    fun routeToList() {
        if (list != null) return
        val child = listBuilder.build(interactor)
        attachChild(child)
        viewController.show(child.viewControllable, LoggedInSlot.list)
        list = child
    }

    fun routeToDetail(todoId: Long) {
        if (detail != null) return
        val child = detailBuilder.build(interactor, todoId) ?: return
        attachChild(child)
        viewController.show(child.viewControllable, LoggedInSlot.detail)
        detail = child
    }

    fun routeAwayFromDetail() {
        val child = detail ?: return
        detachChild(child)
        viewController.hide(child.viewControllable)
        detail = null
    }
}

/**
 * 로그인한 동안 1초마다 세션 시간을 [seconds]로 내보낸다. 시작할 때 0으로 돌아가고, Interactor가 비활성화되면 함께 멈춘다.
 * 뷰는 모른다. 화면 상태는 Interactor가 합쳐서 그린다.
 */
class SessionTimerWorker(private val tickMillis: Long = TICK_MILLIS) : Worker() {
    private val elapsed = MutableStateFlow(0)
    val seconds: StateFlow<Int> = elapsed.asStateFlow()

    override fun didStart(interactorScope: InteractorScope) {
        elapsed.value = 0
        coroutineScope.launch {
            while (true) {
                delay(tickMillis)
                elapsed.value++
            }
        }
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
    }
}
