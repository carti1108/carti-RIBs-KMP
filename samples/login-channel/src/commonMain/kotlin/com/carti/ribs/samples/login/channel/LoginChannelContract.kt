package com.carti.ribs.samples.login.channel

import com.carti.ribs.channel.WireSchema
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// 셸과 주고받는 화면 상태·액션(docs/wire-format.md). login-shared의 뷰 상태와 따로 둔다: 그쪽은 Obj-C 헤더·JS로 export된다.
// sealed 하위 타입 이름이 wire `kind`다(첫 글자 소문자).

@Serializable
internal class RootViewState

@Serializable
internal sealed interface RootViewAction {
    /** 시스템 뒤로 가기. 트리가 처리하지 않으면 아무 일도 없다. */
    @Serializable
    data object BackPressed : RootViewAction
}

@Serializable
internal data class LoggedOutViewState(val isLoading: Boolean, val errorMessage: String?)

@Serializable
internal sealed interface LoggedOutViewAction {
    @Serializable
    data class LoginTapped(val rawName: String) : LoggedOutViewAction
}

@Serializable
internal data class LoggedInViewState(val userName: String, val sessionSeconds: Int)

@Serializable
internal sealed interface LoggedInViewAction {
    @Serializable
    data object LogoutTapped : LoggedInViewAction
}

@Serializable
internal data class TodoItem(val id: Long, val title: String, val isDone: Boolean)

@Serializable
internal data class TodoListViewState(val todos: List<TodoItem>)

@Serializable
internal sealed interface TodoListViewAction {
    @Serializable
    data class TodoTapped(val id: Long) : TodoListViewAction
}

@Serializable
internal data class TodoDetailViewState(val title: String, val isDone: Boolean)

@Serializable
internal sealed interface TodoDetailViewAction {
    @Serializable
    data object ToggleDoneTapped : TodoDetailViewAction

    @Serializable
    data object BackTapped : TodoDetailViewAction
}

/** 이 샘플의 화면 계약. 스키마(docs/schema-json.md)로 Swift 셸 코드를 만든다(`generateLoginSchema` → ribs-swift-gen). */
internal object LoginChannelContract {
    fun schema(): JsonObject = WireSchema.build(
        listOf(
            WireSchema.Feature("Root", RootViewState.serializer().descriptor, RootViewAction.serializer().descriptor, slots = listOf("content")),
            WireSchema.Feature("LoggedOut", LoggedOutViewState.serializer().descriptor, LoggedOutViewAction.serializer().descriptor),
            WireSchema.Feature(
                "LoggedIn",
                LoggedInViewState.serializer().descriptor,
                LoggedInViewAction.serializer().descriptor,
                slots = listOf("list", "detail"),
            ),
            WireSchema.Feature("TodoList", TodoListViewState.serializer().descriptor, TodoListViewAction.serializer().descriptor),
            WireSchema.Feature("TodoDetail", TodoDetailViewState.serializer().descriptor, TodoDetailViewAction.serializer().descriptor),
        ),
    )
}
