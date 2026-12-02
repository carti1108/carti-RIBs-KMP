package com.carti.ribs.samples.multi.root

import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 로그인한 이름을 보안 저장소 셸 기능에 두고 다음 실행에서 이어 가는 흐름(ADR-0017). */
class SavedSessionTest {
    private lateinit var dispatcher: TestDispatcher
    private lateinit var views: FakeViews
    private lateinit var storage: FakeSecureStorage
    private var app: MultiFeatureApp? = null

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = SingleDispatcher(dispatcher)
        views = FakeViews()
        storage = FakeSecureStorage()
    }

    @AfterTest
    fun tearDown() {
        app?.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun savedNameSkipsLogin() {
        storage.values[SavedSession.USER_NAME_KEY] = "kim"

        start()

        val todo = assertIs<FakeTodoView>(views.root.current)
        assertEquals("kim", todo.state!!.userName)
        assertEquals(1, views.root.screens.size)
    }

    @Test
    fun nothingIsShownUntilStorageAnswers() {
        storage.gate = CompletableDeferred()
        start()

        assertNull(views.root.current)

        storage.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()
        assertIs<FakeLoginView>(views.root.current)
    }

    @Test
    fun missingDeniedOrFailedReadShowsLogin() {
        listOf<() -> Unit>(
            {},
            { storage.readResult = SecureReadResult.Denied },
            { storage.failure = SecureStorageException("errSecInteractionNotAllowed (-25308)") },
        ).forEach { arrange ->
            setUp()
            arrange()
            start()
            assertIs<FakeLoginView>(views.root.current)
            tearDown()
            app = null
        }
    }

    @Test
    fun loginAndSignupSaveName() {
        start()
        (views.root.current as FakeLoginView).listener!!.didTapLogin(" kim ")
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("kim", storage.values[SavedSession.USER_NAME_KEY])

        (views.root.current as FakeTodoView).listener!!.didTapSettings()
        (views.root.current as FakeSettingsView).listener!!.didTapLogout()
        (views.root.current as FakeLoginView).listener!!.didTapSignup()
        (views.root.current as FakeSignupView).listener!!.didTapSignup("lee")
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("lee", storage.values[SavedSession.USER_NAME_KEY])
    }

    @Test
    fun logoutDeletesSavedName() {
        storage.values[SavedSession.USER_NAME_KEY] = "kim"
        start()

        (views.root.current as FakeTodoView).listener!!.didTapSettings()
        (views.root.current as FakeSettingsView).listener!!.didTapLogout()
        dispatcher.scheduler.advanceUntilIdle()

        assertIs<FakeLoginView>(views.root.current)
        assertTrue(SavedSession.USER_NAME_KEY !in storage.values)
        assertEquals(listOf("read", "delete"), storage.calls)
    }

    @Test
    fun failedSaveKeepsUserInTodo() {
        start()
        storage.failure = SecureStorageException("disk full")

        (views.root.current as FakeLoginView).listener!!.didTapLogin("kim")
        dispatcher.scheduler.advanceUntilIdle()

        assertIs<FakeTodoView>(views.root.current)
    }

    @Test
    fun stopWhileReadingCancelsRead() {
        storage.gate = CompletableDeferred()
        start()

        app!!.stop()
        app = null
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(storage.cancelled)
        assertNull(views.root.current)
    }

    private fun start() {
        app = MultiFeatureApp(views, FakeTodoRepository(), storage).also { it.start(views.host) }
        dispatcher.scheduler.advanceUntilIdle()
    }
}

/** 메모리에 값을 두는 가짜 셸 기능. [gate]가 있으면 완료될 때까지 기다린다. */
private class FakeSecureStorage : SecureStorage {
    val values = mutableMapOf<String, String>()
    val calls = mutableListOf<String>()
    var readResult: SecureReadResult? = null
    var failure: SecureStorageException? = null
    var gate: CompletableDeferred<Unit>? = null
    var cancelled = false

    override suspend fun read(key: String): SecureReadResult {
        calls += "read"
        await()
        readResult?.let { return it }
        return values[key]?.let { SecureReadResult.Found(it) } ?: SecureReadResult.NotFound
    }

    override suspend fun write(key: String, value: String): SecureWriteResult {
        calls += "write"
        await()
        values[key] = value
        return SecureWriteResult.Done
    }

    override suspend fun delete(key: String): SecureWriteResult {
        calls += "delete"
        await()
        values.remove(key)
        return SecureWriteResult.Done
    }

    private suspend fun await() {
        try {
            gate?.await()
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        }
        failure?.let { throw it }
    }
}
