package com.carti.ribs.samples.multi.todo

import com.carti.ribs.ActionListener
import com.carti.ribs.Builder
import com.carti.ribs.PresentableInteractor
import com.carti.ribs.ViewableRouter
import com.carti.ribs.ViewableRouting
import com.carti.ribs.checkMainThread
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.todo.domain.AddTodosResult
import com.carti.ribs.samples.multi.todo.domain.Todo
import com.carti.ribs.samples.multi.todo.domain.TodoException
import kotlinx.coroutines.launch

class TodoBuilder(dependency: TodoDependency) : Builder<TodoDependency>(dependency), TodoBuildable {
    override fun build(listener: TodoListener): ViewableRouting {
        val view = dependency.makeTodoView()
        val interactor = TodoInteractor(view, dependency.makeTodoUseCases(), dependency.observeCurrentUserUseCase, listener)
        return TodoRouter(interactor, view)
    }
}

/**
 * 활성화될 때 목록을 불러온다. 요청은 활성 구간에 묶여 있어 RIB이 떨어지면 취소된다.
 * 목록은 Repository 캐시가 갖고 이 Interactor는 구독만 한다. 설정 화면에 가려졌다 돌아와도 다시 불러오지 않는다.
 */
class TodoInteractor(
    presenter: TodoViewContract,
    private val useCases: TodoUseCases,
    private val observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val listener: TodoListener,
) : PresentableInteractor<TodoViewContract>(presenter) {
    private var userName = ""

    /** null이면 아직 불러오지 못했다. */
    private var items: List<TodoItem>? = null
    private var isLoading = false
    private var errorMessage: String? = null

    /** 플랫폼 입력의 결과 문구. 다음 사용자 동작이 지운다. */
    private var notice: String? = null

    override fun didBecomeActive() {
        presenter.actions = ActionListener(::handle)
        coroutineScope.launch {
            observeCurrentUserUseCase.execute().collect { user ->
                userName = user?.name?.value.orEmpty()
                render()
            }
        }
        coroutineScope.launch {
            useCases.observe.execute().collect { todos ->
                items = todos.map(Todo::toItem)
                render()
            }
        }
        if (items == null) load() else render()
    }

    override fun willResignActive() {
        presenter.actions = null
    }

    private fun handle(action: TodoViewAction) {
        notice = null
        when (action) {
            is TodoViewAction.ToggleTapped -> didToggle(action.id)
            TodoViewAction.SettingsTapped -> didTapSettings()
            TodoViewAction.RetryTapped -> didTapRetry()
            is TodoViewAction.ListCopied -> didCopyList(action.succeeded)
            is TodoViewAction.FileReceived -> didReceiveFile(action.name, action.text)
        }
    }

    private fun didToggle(id: Int) {
        // 뷰가 보낸 id는 그린 목록에 있어야 한다. 계약 위반은 뷰 호출 자리에서 바로 실패시킨다.
        require(items.orEmpty().any { it.id == id }) { "Unknown todo id: $id" }
        coroutineScope.launch { useCases.toggle.execute(id) }
    }

    private fun didTapSettings() {
        listener.didRequestSettings()
    }

    private fun didCopyList(succeeded: Boolean) {
        notice = if (succeeded) COPIED else COPY_FAILED
        render()
    }

    private fun didReceiveFile(name: String, text: String) {
        coroutineScope.launch {
            notice = when (val result = useCases.add.execute(text)) {
                AddTodosResult.NotLoaded -> NOT_LOADED
                is AddTodosResult.Added -> importNotice(name, result.added, result.skipped)
            }
            render()
        }
    }

    /** 이미 불러오는 중이면 요청을 하나 더 보내지 않는다. */
    private fun didTapRetry() {
        if (isLoading) return
        load()
    }

    private fun load() {
        isLoading = true
        errorMessage = null
        render()
        coroutineScope.launch {
            // 취소(CancellationException)는 잡지 않는다. 비활성화되면 그대로 끝난다.
            try {
                useCases.load.execute()
            } catch (e: TodoException.Unavailable) {
                errorMessage = LOAD_ERROR
            } catch (e: TodoException.Unauthorized) {
                // 다시 시도해도 같으므로 오류 문구 없이 로딩만 끄고, 다시 로그인할지는 부모가 정한다.
                isLoading = false
                render()
                listener.didRequireSignIn()
                return@launch
            }
            isLoading = false
            render()
        }
    }

    private fun render() {
        checkMainThread("TodoViewContract.render")
        presenter.render(
            TodoViewState(
                userName = userName,
                items = items.orEmpty().toTypedArray(),
                isLoading = isLoading,
                errorMessage = errorMessage,
                notice = notice,
            ),
        )
    }

    companion object {
        const val LOAD_ERROR: String = "할 일 목록을 불러오지 못했습니다"
        const val COPIED: String = "목록을 복사했습니다"
        const val COPY_FAILED: String = "목록을 복사하지 못했습니다"
        const val NOT_LOADED: String = "목록을 불러온 뒤에 파일을 더하세요"

        private fun importNotice(name: String, added: Int, skipped: Int): String = when {
            added == 0 -> "${name}에 더할 줄이 없습니다"
            skipped == 0 -> "${name}에서 ${added}개를 더했습니다"
            else -> "${name}에서 ${added}개를 더했습니다. ${skipped}줄은 한 번에 더할 수 있는 수를 넘어 건너뛰었습니다"
        }
    }
}

/** Entity → 화면 항목. 변환은 Interactor 한 곳에서 한다(ADR-0029). */
private fun Todo.toItem(): TodoItem = TodoItem(id = id, title = title, isDone = isDone)

class TodoRouter(interactor: TodoInteractor, view: TodoViewContract) :
    ViewableRouter<TodoInteractor, TodoViewContract>(interactor, view)
