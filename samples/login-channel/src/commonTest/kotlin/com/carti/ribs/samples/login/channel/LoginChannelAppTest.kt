package com.carti.ribs.samples.login.channel

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.RibDispatchersProvider
import com.carti.ribs.channel.ChannelMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** login-shared RIB 트리를 채널 메시지만으로 끝까지 돌린다(ADR-0021, ADR-0026). 셸은 받은 메시지를 문자열 한 줄로 기록한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginChannelAppTest {
    private val dispatcher = StandardTestDispatcher()
    private val log = mutableListOf<String>()
    private val app: LoginChannelApp

    init {
        RibCoroutinesConfig.dispatchers = SingleDispatcher(dispatcher)
        app = LoginChannelApp(authDelayMillis = 0) { log += describe(ChannelMessage.decode(it)) }
    }

    @AfterTest
    fun tearDown() {
        app.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun startMountsRootThenLoggedOutInItsContentSlot() = appTest {
        app.start()
        runCurrent()

        assertEquals(
            listOf(
                "mount 1 Root",
                "render 1 {\"userName\":null}",
                "mount 2 LoggedOut 1/content",
                "render 2 {\"isLoading\":false,\"errorMessage\":null}",
            ),
            log,
        )
    }

    @Test
    fun loginReplacesLoggedOutWithLoggedInAndTheTodoList() = appTest {
        app.start()
        runCurrent()
        log.clear()

        tap("2", """{"kind":"loginTapped","rawName":"kim"}""")

        assertTrue("unmount 2" in log, "$log")
        assertTrue("mount 3 LoggedIn 1/content" in log, "$log")
        assertTrue("render 3 {\"userName\":\"kim\",\"sessionSeconds\":0}" in log, "$log")
        assertTrue("mount 4 TodoList 3/list" in log, "$log")
        assertTrue(log.any { it.startsWith("render 4 {\"todos\":[{\"id\":\"1\",\"title\":\"우유 사기\",\"isDone\":false}") }, "$log")
        assertTrue(log.indexOf("unmount 2") < log.indexOf("mount 3 LoggedIn 1/content"), "slot is freed before reuse: $log")
    }

    @Test
    fun detailOpensInItsOwnSlotTogglesAndClosesWithBack() = appTest {
        loggedIn()

        tap("4", """{"kind":"todoTapped","id":"2"}""")
        assertTrue("mount 5 TodoDetail 3/detail" in log, "$log")
        assertTrue("render 5 {\"title\":\"RIB 문서 읽기\",\"isDone\":false}" in log, "$log")
        log.clear()

        tap("5", """{"kind":"toggleDoneTapped"}""")
        assertTrue("render 5 {\"title\":\"RIB 문서 읽기\",\"isDone\":true}" in log, "$log")
        log.clear()

        tap("5", """{"kind":"backTapped"}""")
        assertEquals("unmount 5", log.first(), "$log")
        assertTrue(log.none { it.startsWith("unmount 4") }, "list stays: $log")
    }

    @Test
    fun rootBackPressClosesTheOpenDetail() = appTest {
        loggedIn()
        tap("4", """{"kind":"todoTapped","id":"1"}""")
        log.clear()

        tap("1", """{"kind":"backPressed"}""")

        assertEquals(listOf("unmount 5"), log)
    }

    @Test
    fun logoutUnmountsTheLoggedInSubtreeAndShowsLoggedOutAgain() = appTest {
        loggedIn()
        log.clear()

        tap("3", """{"kind":"logoutTapped"}""")

        assertEquals(listOf("unmount 4", "unmount 3"), log.take(2))
        assertTrue(log.any { it.matches(Regex("mount \\d+ LoggedOut 1/content")) }, "$log")
    }

    @Test
    fun savedStateRestoresTheLoggedInUserAndTheOpenDetail() = runTest(dispatcher) {
        val saved = try {
            loggedIn()
            tap("4", """{"kind":"todoTapped","id":"2"}""")
            app.saveState()
        } finally {
            app.stop()
        }
        val restoredLog = mutableListOf<String>()
        val restored = LoginChannelApp(authDelayMillis = 0) { restoredLog += describe(ChannelMessage.decode(it)) }

        try {
            restored.start(savedState = saved)
            runCurrent()

            assertTrue("render 1 {\"userName\":\"kim\"}" in restoredLog, "$restoredLog")
            assertTrue(restoredLog.none { it.contains("LoggedOut") }, "$restoredLog")
            assertTrue(restoredLog.any { it.matches(Regex("mount \\d+ TodoDetail \\d+/detail")) }, "$restoredLog")
        } finally {
            restored.stop()
        }
    }

    @Test
    fun todoCountFillsTheListWithNumberedTodos() = runTest(dispatcher) {
        val renders = mutableListOf<ChannelMessage.Render>()
        val measured = LoginChannelApp(authDelayMillis = 0, todoCount = 100) { message ->
            (ChannelMessage.decode(message) as? ChannelMessage.Render)?.let { renders += it }
        }
        try {
            measured.start()
            runCurrent()
            measured.send("""{"v":1,"op":"action","screenId":"2","action":{"kind":"loginTapped","rawName":"kim"}}""")
            runCurrent()

            val todos = renders.last { it.screenId == "4" }.state.jsonObject.getValue("todos").jsonArray
            assertEquals(100, todos.size)
            assertEquals("할 일 100", todos.last().jsonObject.getValue("title").jsonPrimitive.content)
        } finally {
            measured.stop()
        }
    }

    @Test
    fun todoCountMustBePositive() {
        assertFailsWith<IllegalArgumentException> { LoginChannelApp(authDelayMillis = 0, todoCount = 0) {} }
    }

    @Test
    fun schemaListsEveryScreenWithItsSlots() {
        val schema = LoginChannelContract.schema()

        val features = schema.getValue("features").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf("Root" to listOf("content"), "LoggedOut" to emptyList(), "LoggedIn" to listOf("list", "detail"), "TodoList" to emptyList(), "TodoDetail" to emptyList()),
            features.map { feature ->
                feature.getValue("name").jsonPrimitive.content to feature.getValue("slots").jsonArray.map { it.jsonPrimitive.content }
            },
        )
    }

    /** 로그인하면 세션 타이머가 계속 돈다. 본문이 끝나면 트리를 멈춰야 runTest가 남은 작업을 기다리며 끝없이 돌지 않는다. */
    private fun appTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            app.stop()
        }
    }

    private fun TestScope.loggedIn() {
        app.start()
        runCurrent()
        tap("2", """{"kind":"loginTapped","rawName":"kim"}""")
        log.clear()
    }

    private fun TestScope.tap(screenId: String, action: String) {
        app.send("""{"v":1,"op":"action","screenId":"$screenId","action":$action}""")
        runCurrent()
    }

    private fun describe(message: ChannelMessage): String = when (message) {
        is ChannelMessage.Mount -> "mount ${message.screenId} ${message.feature}" + (message.parentId?.let { " $it/${message.slot}" } ?: "")
        is ChannelMessage.Render -> "render ${message.screenId} ${message.state}"
        is ChannelMessage.Unmount -> "unmount ${message.screenId}"
        else -> message.toString()
    }
}

private class SingleDispatcher(dispatcher: CoroutineDispatcher) : RibDispatchersProvider {
    override val Main: CoroutineDispatcher = dispatcher
    override val MainImmediate: CoroutineDispatcher = dispatcher
    override val Default: CoroutineDispatcher = dispatcher
    override val Unconfined: CoroutineDispatcher = dispatcher
}
