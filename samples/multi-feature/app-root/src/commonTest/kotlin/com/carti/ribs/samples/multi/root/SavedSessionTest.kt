package com.carti.ribs.samples.multi.root

import com.carti.ribs.samples.multi.login.LoginViewAction
import com.carti.ribs.samples.multi.settings.SettingsViewAction
import com.carti.ribs.samples.multi.signup.SignupViewAction
import com.carti.ribs.samples.multi.todo.TodoViewAction
import com.carti.ribs.RibCoroutinesConfig
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import com.carti.ribs.testing.ShellCallRecorder
import com.carti.ribs.testing.ShellRequest
import com.carti.ribs.testing.next
import com.carti.ribs.testing.respond
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 로그인한 이름을 보안 저장소 셸 기능에 두고 다음 실행에서 이어 가는 흐름(ADR-0017).
 * 저장소 요청은 기록기로 받아 응답한다(ADR-0018): 이 동작이면 이 요청이 나가고, 이 응답이면 이 화면이 된다.
 */
class SavedSessionTest {
    private lateinit var dispatcher: TestDispatcher
    private lateinit var views: FakeViews
    private lateinit var recorder: ShellCallRecorder
    private var app: MultiFeatureApp? = null

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        RibCoroutinesConfig.dispatchers = SingleDispatcher(dispatcher)
        views = FakeViews()
        recorder = ShellCallRecorder()
    }

    @AfterTest
    fun tearDown() {
        app?.stop()
        RibCoroutinesConfig.reset()
    }

    @Test
    fun savedNameSkipsLogin() {
        start()

        val read = recorder.next<Read>()
        assertEquals(Read(SavedSession.USER_NAME_KEY), read.request)
        answer { read.respond(SecureReadResult.Found("kim")) }

        val todo = assertIs<FakeTodoView>(views.root.current)
        assertEquals("kim", todo.state!!.userName)
        assertEquals(1, views.root.screens.size)
        recorder.assertNoPending()
    }

    @Test
    fun nothingIsShownUntilStorageAnswers() {
        start()

        assertNull(views.root.current)

        answer { recorder.next<Read>().respond(SecureReadResult.NotFound) }
        assertIs<FakeLoginView>(views.root.current)
    }

    @Test
    fun missingDeniedOrFailedReadShowsLogin() {
        listOf<(ShellCallRecorder) -> Unit>(
            { it.next<Read>().respond(SecureReadResult.NotFound) },
            { it.next<Read>().respond(SecureReadResult.Denied) },
            { it.next<Read>().fail(SecureStorageException("errSecInteractionNotAllowed (-25308)")) },
        ).forEach { reply ->
            tearDown()
            setUp()
            start()
            answer { reply(recorder) }
            assertIs<FakeLoginView>(views.root.current)
            recorder.assertNoPending()
        }
    }

    @Test
    fun loginAndSignupSaveNameAndLogoutDeletesIt() {
        startLoggedOut()

        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.LoginTapped(" kim "))
        dispatcher.scheduler.runCurrent()
        val save = recorder.next<Write>()
        assertEquals(Write(SavedSession.USER_NAME_KEY, "kim"), save.request)
        answer { save.respond(SecureWriteResult.Done) }
        assertIs<FakeTodoView>(views.root.current)

        (views.root.current as FakeTodoView).actions!!.onAction(TodoViewAction.SettingsTapped)
        (views.root.current as FakeSettingsView).actions!!.onAction(SettingsViewAction.LogoutTapped)
        dispatcher.scheduler.runCurrent()
        answer { recorder.next<Delete>().respond(SecureWriteResult.Done) }
        assertIs<FakeLoginView>(views.root.current)

        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.SignupTapped)
        (views.root.current as FakeSignupView).actions!!.onAction(SignupViewAction.SignupTapped("lee"))
        dispatcher.scheduler.runCurrent()
        answer { recorder.next<Write>().respond(SecureWriteResult.Done) }

        assertEquals(
            listOf(
                Read(SavedSession.USER_NAME_KEY),
                Write(SavedSession.USER_NAME_KEY, "kim"),
                Delete(SavedSession.USER_NAME_KEY),
                Write(SavedSession.USER_NAME_KEY, "lee"),
            ),
            recorder.requests,
        )
        recorder.assertNoPending()
    }

    @Test
    fun failedSaveKeepsUserInTodo() {
        startLoggedOut()

        (views.root.current as FakeLoginView).actions!!.onAction(LoginViewAction.LoginTapped("kim"))
        dispatcher.scheduler.runCurrent()
        answer { recorder.next<Write>().fail(SecureStorageException("disk full")) }

        assertIs<FakeTodoView>(views.root.current)
        recorder.assertNoPending()
    }

    @Test
    fun stopWhileReadingCancelsRead() {
        start()
        val read = recorder.next<Read>()

        app!!.stop()
        app = null
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(read.isCancelled)
        assertNull(views.root.current)
        recorder.assertNoPending()
    }

    /** 앱을 시작하고 저장소 읽기 요청이 나갈 때까지 돌린다. */
    private fun start() {
        app = MultiFeatureApp(views, FakeTodoRepository(), RecordingSecureStorage(recorder)).also { it.start(views.host) }
        dispatcher.scheduler.runCurrent()
    }

    private fun startLoggedOut() {
        start()
        answer { recorder.next<Read>().respond(SecureReadResult.NotFound) }
    }

    /** 응답을 넣고, 그 결과로 생기는 일을 끝까지 돌린다. */
    private fun answer(reply: () -> Unit) {
        reply()
        dispatcher.scheduler.advanceUntilIdle()
    }
}

private data class Read(val key: String) : ShellRequest<SecureReadResult>
private data class Write(val key: String, val value: String) : ShellRequest<SecureWriteResult>
private data class Delete(val key: String) : ShellRequest<SecureWriteResult>

/** [SecureStorage]의 기록용 가짜. 호출마다 요청 객체를 기록기에 넘긴다. */
private class RecordingSecureStorage(private val recorder: ShellCallRecorder) : SecureStorage {
    override suspend fun read(key: String): SecureReadResult = recorder.await(Read(key))

    override suspend fun write(key: String, value: String): SecureWriteResult = recorder.await(Write(key, value))

    override suspend fun delete(key: String): SecureWriteResult = recorder.await(Delete(key))
}
