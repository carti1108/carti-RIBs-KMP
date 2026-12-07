package com.carti.ribs.samples.multi.todo.data

import com.carti.ribs.samples.multi.todo.domain.Todo
import com.carti.ribs.samples.multi.todo.domain.TodoException
import com.carti.ribs.samples.multi.todo.testing.FakeTodoRemoteDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

class TodoRepositoryImplTest {
    private val remote = FakeTodoRemoteDataSource(listOf(TodoDto(1, "우유 사기", false), TodoDto(2, "운동", true)))
    private val repository = TodoRepositoryImpl(remote)

    @Test
    fun refreshConvertsDtosToTodos() = runTest {
        repository.refresh()

        assertEquals(listOf(Todo(1, "우유 사기", false), Todo(2, "운동", true)), repository.observeTodos().first())
    }

    @Test
    fun observeEmitsNothingBeforeFirstRefreshThenEveryChange() = runTest {
        val seen = mutableListOf<List<Todo>>()
        val job = launch { repository.observeTodos().take(2).toList(seen) }
        runCurrent()
        assertEquals(emptyList(), seen)

        repository.refresh()
        runCurrent()
        repository.toggle(1)
        job.join()

        assertEquals(listOf(false, true), seen.map { it.first().isDone })
    }

    @Test
    fun unauthorizedBecomesDomainUnauthorized() = runTest {
        val cause = TodoRemoteException.Unauthorized("HTTP 401")
        remote.failure = cause

        val error = assertFailsWith<TodoException.Unauthorized> { repository.refresh() }

        assertSame(cause, error.cause)
    }

    @Test
    fun otherRemoteFailureBecomesUnavailable() = runTest {
        remote.failure = TodoRemoteException.Failed("HTTP 503")

        val error = assertFailsWith<TodoException.Unavailable> { repository.refresh() }

        assertIs<TodoRemoteException.Failed>(error.cause)
    }

    @Test
    fun cancellationIsNotConverted() = runTest {
        remote.failure = CancellationException("취소")

        assertFailsWith<CancellationException> { repository.refresh() }
    }

    @Test
    fun toggleUnknownIdIsContractViolation() = runTest {
        repository.refresh()

        assertFailsWith<IllegalArgumentException> { repository.toggle(99) }
    }

    @Test
    fun addAppendsUndoneTodosWithNextIds() = runTest {
        repository.refresh()

        repository.add(listOf("빨래", "설거지"))

        assertEquals(
            listOf(Todo(3, "빨래", false), Todo(4, "설거지", false)),
            repository.observeTodos().first().drop(2),
        )
    }

    @Test
    fun addBeforeRefreshIsNotLoaded() = runTest {
        assertFailsWith<TodoException.NotLoaded> { repository.add(listOf("빨래")) }
    }
}
