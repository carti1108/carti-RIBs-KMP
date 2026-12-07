package com.carti.ribs.samples.multi.todo.domain

import com.carti.ribs.samples.multi.todo.testing.FakeTodoRepository
import com.carti.ribs.samples.multi.todo.testing.sampleTodos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TodoUseCasesTest {
    private val repository = FakeTodoRepository(remote = sampleTodos)

    @Test
    fun loadThenObserveGivesLoadedTodos() = runTest {
        LoadTodosUseCaseImpl(repository).execute()

        assertEquals(sampleTodos, ObserveTodosUseCaseImpl(repository).execute().first())
    }

    @Test
    fun loadPassesRepositoryErrorThrough() = runTest {
        repository.failure = TodoException.Unauthorized("401")

        assertFailsWith<TodoException.Unauthorized> { LoadTodosUseCaseImpl(repository).execute() }
    }

    @Test
    fun toggleFlipsOnlyThatTodo() = runTest {
        repository.refresh()

        ToggleTodoUseCaseImpl(repository).execute(sampleTodos[1].id)

        val todos = repository.observeTodos().first()
        assertEquals(listOf(false, true, false), todos.map(Todo::isDone))
    }

    @Test
    fun addTodosTakesTrimmedNonBlankLines() = runTest {
        repository.refresh()

        val result = AddTodosUseCaseImpl(repository).execute(" 빨래 \n\n  \n설거지")

        assertEquals(AddTodosResult.Added(added = 2, skipped = 0), result)
        assertEquals(listOf("빨래", "설거지"), repository.observeTodos().first().drop(sampleTodos.size).map(Todo::title))
    }

    @Test
    fun addTodosSkipsLinesOverTheLimit() = runTest {
        repository.refresh()
        val text = (1..AddTodosUseCaseImpl.MAX_TODOS_PER_ADD + 3).joinToString("\n") { "할 일 $it" }

        val result = AddTodosUseCaseImpl(repository).execute(text)

        assertEquals(AddTodosResult.Added(added = AddTodosUseCaseImpl.MAX_TODOS_PER_ADD, skipped = 3), result)
    }

    @Test
    fun addTodosBeforeLoadIsNotLoaded() = runTest {
        assertEquals(AddTodosResult.NotLoaded, AddTodosUseCaseImpl(repository).execute("빨래"))
    }

    @Test
    fun toggledFlipsDone() {
        assertEquals(Todo(1, "우유", isDone = true), Todo(1, "우유", isDone = false).toggled())
    }
}
