package com.carti.ribs.samples.login.channel

import com.carti.ribs.channel.WireSchema
import com.carti.ribs.samples.login.LoggedInSlot
import com.carti.ribs.samples.login.LoggedInViewAction
import com.carti.ribs.samples.login.LoggedInViewState
import com.carti.ribs.samples.login.LoggedOutViewAction
import com.carti.ribs.samples.login.LoggedOutViewState
import com.carti.ribs.samples.login.RootSlot
import com.carti.ribs.samples.login.RootViewAction
import com.carti.ribs.samples.login.RootViewState
import com.carti.ribs.samples.login.TodoDetailViewAction
import com.carti.ribs.samples.login.TodoDetailViewState
import com.carti.ribs.samples.login.TodoListViewAction
import com.carti.ribs.samples.login.TodoListViewState
import kotlinx.serialization.json.JsonObject

/**
 * 이 샘플의 화면 계약 목록. 계약 상태·액션 타입(login-shared)이 그대로 wire 타입이다(ADR-0027).
 * 스키마(docs/schema-json.md)로 Swift 셸 코드를 만든다(`generateLoginSwift`).
 */
internal object LoginChannelContract {
    fun schema(): JsonObject = WireSchema.build(
        listOf(
            WireSchema.Feature("Root", RootViewState.serializer().descriptor, RootViewAction.serializer().descriptor, slots = RootSlot.entries.map { it.name }),
            WireSchema.Feature("LoggedOut", LoggedOutViewState.serializer().descriptor, LoggedOutViewAction.serializer().descriptor),
            WireSchema.Feature(
                "LoggedIn",
                LoggedInViewState.serializer().descriptor,
                LoggedInViewAction.serializer().descriptor,
                slots = LoggedInSlot.entries.map { it.name },
            ),
            WireSchema.Feature("TodoList", TodoListViewState.serializer().descriptor, TodoListViewAction.serializer().descriptor),
            WireSchema.Feature("TodoDetail", TodoDetailViewState.serializer().descriptor, TodoDetailViewAction.serializer().descriptor),
        ),
    )
}
