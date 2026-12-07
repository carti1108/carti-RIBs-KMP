@file:OptIn(ExperimentalJsExport::class)

package com.carti.ribs.samples.multi.todo

import com.carti.ribs.Dependency
import com.carti.ribs.StateView
import com.carti.ribs.ViewableRouting
import com.carti.ribs.samples.multi.auth.domain.ObserveCurrentUserUseCase
import com.carti.ribs.samples.multi.todo.domain.AddTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.LoadTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.ObserveTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.ToggleTodoUseCase
import kotlinx.serialization.Serializable
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// 할 일 피처의 공개 계약. 구현은 todo-impl에 있다.
// JS로 내보내는 타입이라 Long 대신 Int, List 대신 Array를 쓴다(ADR-0009). 같은 타입이 wire 타입이다(ADR-0027).

@JsExport
@Serializable
data class TodoItem(val id: Int, val title: String, val isDone: Boolean)

/**
 * [isLoading] 동안에는 [items]가 비어 있다. 불러오기에 실패하면 [errorMessage]가 있다.
 * [notice]는 복사·파일 같은 플랫폼 입력의 결과 문구다. 다음 동작으로 다시 그릴 때 지워진다.
 */
@JsExport
@Serializable
class TodoViewState(
    val userName: String,
    val items: Array<TodoItem>,
    val isLoading: Boolean,
    val errorMessage: String?,
    val notice: String?,
)

/**
 * 뷰 → 공유 코드: 사용자 입력(ADR-0027). 클립보드·파일 같은 플랫폼 입력은 뷰가 플랫폼 API로 처리하고 결과 하나만 넘긴다(ADR-0016).
 */
@Serializable
sealed interface TodoViewAction {
    @Serializable
    data class ToggleTapped(val id: Int) : TodoViewAction

    @Serializable
    data object SettingsTapped : TodoViewAction

    @Serializable
    data object RetryTapped : TodoViewAction

    /** 뷰가 목록 제목들을 클립보드에 썼다. 권한 거절 등으로 실패하면 [succeeded]가 false다. */
    @Serializable
    data class ListCopied(val succeeded: Boolean) : TodoViewAction

    /** 파일을 받았다(선택이든 끌어다 놓기든). [text]는 뷰가 읽은 텍스트로, 뷰가 앞부분만 읽어 크기를 제한한다. */
    @Serializable
    data class FileReceived(val name: String, val text: String) : TodoViewAction
}

/** 뷰 계약(ADR-0027). */
typealias TodoViewContract = StateView<TodoViewState, TodoViewAction>

/**
 * 할 일 화면 하나가 쓰는 UseCase 한 벌. 같은 Repository 인스턴스를 공유한다.
 * 목록 캐시의 수명은 이 한 벌을 만든 쪽이 정한다(ADR-0029).
 */
class TodoUseCases(
    val load: LoadTodosUseCase,
    val observe: ObserveTodosUseCase,
    val toggle: ToggleTodoUseCase,
    val add: AddTodosUseCase,
)

/** 플랫폼이 구현하는 부분. 뷰만 만든다. */
interface TodoViewFactory {
    fun makeTodoView(): TodoViewContract
}

interface TodoDependency : Dependency, TodoViewFactory {
    val observeCurrentUserUseCase: ObserveCurrentUserUseCase

    /** 붙일 때마다 부른다. 새 Repository로 만든 한 벌을 돌려주어 목록 캐시가 할 일 RIB과 함께 사라진다. */
    fun makeTodoUseCases(): TodoUseCases
}

interface TodoListener {
    fun didRequestSettings()

    /** 목록 요청이 인증 거절됐다. 다시 로그인해야 한다. */
    fun didRequireSignIn()
}

interface TodoBuildable {
    fun build(listener: TodoListener): ViewableRouting
}
