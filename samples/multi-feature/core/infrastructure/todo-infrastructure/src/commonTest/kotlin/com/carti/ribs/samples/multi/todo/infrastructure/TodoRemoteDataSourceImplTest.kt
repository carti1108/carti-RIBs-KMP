package com.carti.ribs.samples.multi.todo.infrastructure

import com.carti.ribs.samples.multi.network.HttpRequest
import com.carti.ribs.samples.multi.network.HttpResponse
import com.carti.ribs.samples.multi.network.HttpTransportException
import com.carti.ribs.samples.multi.network.testing.FakeHttpTransport
import com.carti.ribs.samples.multi.todo.data.TodoDto
import com.carti.ribs.samples.multi.todo.data.TodoRemoteException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TodoRemoteDataSourceImplTest {
    @Test
    fun fetchTodosDecodesResponseBody() = runTest {
        val transport = FakeHttpTransport(
            HttpResponse(200, """[{"id":1,"title":"우유 사기","done":false},{"id":2,"title":"운동","done":true}]"""),
        )

        val todos = TodoRemoteDataSourceImpl(transport, BASE_URL).fetchTodos()

        assertEquals(listOf(TodoDto(1, "우유 사기", false), TodoDto(2, "운동", true)), todos)
        assertEquals(listOf(HttpRequest("$BASE_URL/todos")), transport.requests)
    }

    @Test
    fun nonSuccessStatusIsFailed() = runTest {
        val error = assertFailsWith<TodoRemoteException.Failed> { fetch(HttpResponse(503, "")) }

        assertTrue("503" in error.message.orEmpty())
    }

    @Test
    fun malformedBodyIsFailed() = runTest {
        val error = assertFailsWith<TodoRemoteException.Failed> { fetch(HttpResponse(200, "not json")) }

        assertIs<TodoApiException.InvalidResponse>(error.cause)
    }

    @Test
    fun transportFailureIsFailed() = runTest {
        val transport = FakeHttpTransport(failure = HttpTransportException("연결 실패"))

        val error = assertFailsWith<TodoRemoteException.Failed> { TodoRemoteDataSourceImpl(transport, BASE_URL).fetchTodos() }

        assertIs<TodoApiException.Unreachable>(error.cause)
    }

    @Test
    fun unauthorizedIsUnauthorized() = runTest {
        val error = assertFailsWith<TodoRemoteException.Unauthorized> { fetch(HttpResponse(401, "")) }

        assertIs<TodoApiException.Unauthorized>(error.cause)
    }

    @Test
    fun forbiddenIsFailed() = runTest {
        assertFailsWith<TodoRemoteException.Failed> { fetch(HttpResponse(403, "")) }
    }

    @Test
    fun cancellationIsNotConverted() = runTest {
        val transport = FakeHttpTransport(failure = CancellationException("취소"))

        assertFailsWith<CancellationException> { TodoRemoteDataSourceImpl(transport, BASE_URL).fetchTodos() }
    }

    @Test
    fun sampleServerServesTodoList() = runTest {
        val todos = TodoRemoteDataSourceImpl(SampleTodoServer(), SampleTodoServer.BASE_URL).fetchTodos()

        assertEquals(listOf("우유 사기", "운동하기", "책 읽기"), todos.map { it.title })
        assertTrue(todos.none { it.done })
    }

    @Test
    fun sampleServerAnswersNotFoundForUnknownUrl() = runTest {
        val response = SampleTodoServer().send(HttpRequest("${SampleTodoServer.BASE_URL}/unknown"))

        assertEquals(404, response.statusCode)
    }

    private suspend fun fetch(response: HttpResponse): List<TodoDto> =
        TodoRemoteDataSourceImpl(FakeHttpTransport(response), BASE_URL).fetchTodos()

    private companion object {
        const val BASE_URL = "https://api.example.test"
    }
}
