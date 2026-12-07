package com.carti.ribs.samples.multi.todo.infrastructure

import com.carti.ribs.samples.multi.network.HttpRequest
import com.carti.ribs.samples.multi.network.HttpResponse
import com.carti.ribs.samples.multi.network.HttpTransportException
import com.carti.ribs.samples.multi.network.ProblemDetails
import com.carti.ribs.samples.multi.network.RequestMethod
import com.carti.ribs.samples.multi.network.testing.FakeHttpTransport
import com.carti.ribs.samples.multi.todo.data.TodoDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class TodoApiClientTest {
    @Test
    fun fetchTodosSendsGetAndDecodesList() = runTest {
        val transport = FakeHttpTransport(HttpResponse(200, """[{"id":1,"title":"우유","done":true,"extra":0}]"""))

        val todos = TodoApiClient(transport, BASE_URL).fetchTodos()

        assertEquals(listOf(TodoDto(1, "우유", true)), todos)
        assertEquals(HttpRequest("$BASE_URL/todos"), transport.requests.single())
    }

    @Test
    fun createTodoPostsJsonAndDecodesCreatedItem() = runTest {
        val transport = FakeHttpTransport(HttpResponse(201, """{"id":9,"title":"새 \"할 일\"","done":false}"""))

        val created = TodoApiClient(transport, BASE_URL).createTodo("새 \"할 일\"")

        assertEquals(TodoDto(9, "새 \"할 일\"", false), created)
        val request = transport.requests.single()
        assertEquals(RequestMethod.POST, request.method)
        assertEquals("$BASE_URL/todos", request.url)
        assertEquals(mapOf("Content-Type" to "application/json"), request.headers)
        assertEquals("""{"title":"새 \"할 일\""}""", request.body)
    }

    @Test
    fun unauthorizedCarriesProblemDetails() = runTest {
        val body = """{"type":"https://example.test/expired","title":"토큰 만료","status":401}"""
        val client = TodoApiClient(FakeHttpTransport(HttpResponse(401, body)), BASE_URL)

        val error = assertFailsWith<TodoApiException.Unauthorized> { client.fetchTodos() }

        assertEquals(ProblemDetails("https://example.test/expired", "토큰 만료", 401, null, null), error.problem)
    }

    @Test
    fun conflictCarriesProblemDetails() = runTest {
        val client = TodoApiClient(FakeHttpTransport(HttpResponse(409, """{"title":"이미 있음"}""")), BASE_URL)

        val error = assertFailsWith<TodoApiException.Conflict> { client.createTodo("우유") }

        assertEquals("이미 있음", error.problem?.title)
        assertEquals(ProblemDetails.ABOUT_BLANK, error.problem?.type)
    }

    @Test
    fun otherStatusIsBadStatusWithoutProblemWhenBodyIsNotJsonObject() = runTest {
        val client = TodoApiClient(FakeHttpTransport(HttpResponse(502, "<html>Bad Gateway</html>")), BASE_URL)

        val error = assertFailsWith<TodoApiException.BadStatus> { client.fetchTodos() }

        assertEquals(502, error.status)
        assertNull(error.problem)
    }

    @Test
    fun transportFailureIsUnreachable() = runTest {
        val client = TodoApiClient(FakeHttpTransport(failure = HttpTransportException("연결 실패")), BASE_URL)

        val error = assertFailsWith<TodoApiException.Unreachable> { client.fetchTodos() }

        assertIs<HttpTransportException>(error.cause)
    }

    @Test
    fun unreadableSuccessBodyIsInvalidResponse() = runTest {
        val client = TodoApiClient(FakeHttpTransport(HttpResponse(201, """{"id":"x"}""")), BASE_URL)

        assertFailsWith<TodoApiException.InvalidResponse> { client.createTodo("우유") }
    }

    @Test
    fun cancellationIsNotWrapped() = runTest {
        val client = TodoApiClient(FakeHttpTransport(failure = CancellationException("취소")), BASE_URL)

        assertFailsWith<CancellationException> { client.fetchTodos() }
    }

    private companion object {
        const val BASE_URL = "https://api.example.test"
    }
}
