package com.carti.ribs.samples.multi.ios

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.channel.ChannelMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** multi-feature RIB 트리를 채널 메시지만으로 돌린다. 세션 저장은 셸 기능 `SecureStorage` 요청으로 나간다(ADR-0023). */
@OptIn(ExperimentalCoroutinesApi::class)
class MultiFeatureChannelAppTest {
    private val dispatcher = StandardTestDispatcher()
    private val messages = mutableListOf<ChannelMessage>()
    private val app: MultiFeatureChannelApp

    init {
        RibCoroutinesConfig.dispatchers = TestDispatchers(dispatcher)
        app = MultiFeatureChannelApp(todoBaseUrl = null) { messages += ChannelMessage.decode(it) }
    }

    @AfterTest
    fun tearDown() {
        RibCoroutinesConfig.reset()
    }

    @Test
    fun savedSessionIsReadThenLoginIsShownInTheMainSlot() = appTest {
        app.start()
        runCurrent()

        val read = lastRequest()
        assertEquals("SecureStorage" to "read", read.capability to read.method)
        respond(read.requestId, """{"kind":"success","value":null}""")

        assertTrue(mounted("Login", parent = "1", slot = "main"), "$messages")
    }

    @Test
    fun loginShowsTodoAndSavesTheSession() = appTest {
        startAtLogin()

        act(screenOf("Login"), """{"kind":"loginTapped","rawName":"kim"}""")
        val write = lastRequest()
        assertEquals("write", write.method)
        assertEquals("""{"key":"session.userName","value":"kim"}""", write.args.toString())

        // 저장이 끝나야 로그인 UseCase가 끝나고 할 일로 간다(ADR-0029).
        respond(write.requestId, """{"kind":"success"}""")
        assertTrue(mounted("Todo", parent = "1", slot = "main"), "$messages")
    }

    @Test
    fun settingsOpensOverTodoAndClosingKeepsTodoMounted() = appTest {
        startAtLogin()
        act(screenOf("Login"), """{"kind":"loginTapped","rawName":"kim"}""")
        respond(lastRequest().requestId, """{"kind":"success"}""")
        val todo = screenOf("Todo")

        act(todo, """{"kind":"settingsTapped"}""")
        assertTrue(mounted("Settings", parent = "1", slot = "overlay"), "$messages")
        val settings = screenOf("Settings")
        messages.clear()

        act(settings, """{"kind":"closeTapped"}""")

        assertEquals(listOf<ChannelMessage>(ChannelMessage.Unmount(settings)), messages.filterNot { it is ChannelMessage.Render })
    }

    @Test
    fun storedNameSkipsLogin() = appTest {
        app.start()
        runCurrent()

        respond(lastRequest().requestId, """{"kind":"success","value":"lee"}""")

        assertTrue(mounted("Todo", parent = "1", slot = "main"), "$messages")
        assertTrue(messages.none { it is ChannelMessage.Mount && it.feature == "Login" })
    }

    @Test
    fun schemaHasEveryScreenAndTheSecureStorageCapability() {
        val schema = MultiFeatureChannelContract.schema()

        assertEquals(
            listOf("Root", "Login", "Signup", "Todo", "Settings"),
            schema.getValue("features").jsonArray.map { it.jsonObject.getValue("name").jsonPrimitive.content },
        )
        assertEquals(
            listOf("SecureStorage"),
            schema.getValue("shellCapabilities").jsonArray.map { it.jsonObject.getValue("name").jsonPrimitive.content },
        )
    }

    /** 본문이 끝나면 트리를 멈춰 runTest가 남은 작업을 기다리며 끝없이 돌지 않게 한다. */
    private fun appTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            app.stop()
        }
    }

    private fun TestScope.startAtLogin() {
        app.start()
        runCurrent()
        respond(lastRequest().requestId, """{"kind":"success","value":null}""")
    }

    private fun TestScope.act(screenId: String, action: String) {
        app.send("""{"v":1,"op":"action","screenId":"$screenId","action":$action}""")
        advanceUntilIdle()
    }

    private fun TestScope.respond(requestId: String, result: String) {
        app.send("""{"v":1,"op":"response","requestId":"$requestId","result":$result}""")
        advanceUntilIdle()
    }

    private fun lastRequest(): ChannelMessage.Request = messages.filterIsInstance<ChannelMessage.Request>().last()

    private fun screenOf(feature: String): String =
        messages.filterIsInstance<ChannelMessage.Mount>().last { it.feature == feature }.screenId

    private fun mounted(feature: String, parent: String, slot: String): Boolean =
        messages.any { it is ChannelMessage.Mount && it.feature == feature && it.parentId == parent && it.slot == slot }
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
