package com.carti.ribs.samples.multi.ios

import com.carti.ribs.channel.WireSchema
import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.login.LoginViewState
import com.carti.ribs.samples.multi.root.RootSlot
import com.carti.ribs.samples.multi.root.RootViewAction
import com.carti.ribs.samples.multi.root.RootViewState
import com.carti.ribs.samples.multi.securestorage.channel.SecureStorageWire
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewState
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.signup.SignupViewState
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.samples.multi.todo.TodoViewState
import kotlinx.serialization.json.JsonObject

/** 화면 계약 목록과 셸 기능. 스키마(docs/schema-json.md)로 Swift 셸 코드를 만든다(`generateChannelSwift`). */
internal object MultiFeatureChannelContract {
    fun schema(): JsonObject = WireSchema.build(
        listOf(
            WireSchema.Feature("Root", RootViewState.serializer().descriptor, RootViewAction.serializer().descriptor, slots = RootSlot.entries.map { it.name }),
            WireSchema.Feature("Login", LoginViewState.serializer().descriptor, LoginViewAction.serializer().descriptor),
            WireSchema.Feature("Signup", SignupViewState.serializer().descriptor, SignupViewAction.serializer().descriptor),
            WireSchema.Feature("Todo", TodoViewState.serializer().descriptor, TodoViewAction.serializer().descriptor),
            WireSchema.Feature("Settings", SettingsViewState.serializer().descriptor, SettingsViewAction.serializer().descriptor),
        ),
        shellCapabilities = listOf(SecureStorageWire.capability),
    )
}
