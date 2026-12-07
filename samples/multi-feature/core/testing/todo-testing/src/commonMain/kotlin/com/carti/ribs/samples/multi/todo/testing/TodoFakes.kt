package com.carti.ribs.samples.multi.todo.testing

import com.carti.ribs.samples.multi.todo.data.TodoDto
import com.carti.ribs.samples.multi.todo.data.TodoRemoteDataSource
import com.carti.ribs.samples.multi.todo.domain.AddTodosResult
import com.carti.ribs.samples.multi.todo.domain.AddTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.LoadTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.ObserveTodosUseCase
import com.carti.ribs.samples.multi.todo.domain.Todo
import com.carti.ribs.samples.multi.todo.domain.TodoException
import com.carti.ribs.samples.multi.todo.domain.TodoRepository
import com.carti.ribs.samples.multi.todo.domain.ToggleTodoUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/** 완료하지 않은 할 일 셋. */
val sampleTodos: List<Todo> = listOf(
    Todo(1, "우유 사기", isDone = false),
    Todo(2, "운동하기", isDone = false),
    Todo(3, "책 읽기", isDone = false),
)

/** 메모리에서 동작하는 [TodoRepository]. [refresh]는 [remote]를 불러오고, [failure]가 있으면 던진다. */
class FakeTodoRepository(var remote: List<Todo> = sampleTodos) : TodoRepository {
    private val todos = MutableStateFlow<List<Todo>?>(null)
    var failure: Throwable? = null

    override fun observeTodos(): Flow<List<Todo>> = todos.filterNotNull()

    override suspend fun refresh() {
        failure?.let { throw it }
        todos.value = remote
    }

    override suspend fun toggle(id: Int) {
        val current = checkNotNull(todos.value) { "불러오기 전에 토글했다" }
        todos.value = current.map { if (it.id == id) it.toggled() else it }
    }

    override suspend fun add(titles: List<String>) {
        val current = todos.value ?: throw TodoException.NotLoaded("불러오기 전")
        val firstId = (current.maxOfOrNull { it.id } ?: 0) + 1
        todos.value = current + titles.mapIndexed { index, title -> Todo(firstId + index, title, isDone = false) }
    }
}

/** 정해 둔 [todos]를 돌려주거나 [failure]를 던지는 [TodoRemoteDataSource]. */
class FakeTodoRemoteDataSource(var todos: List<TodoDto> = emptyList()) : TodoRemoteDataSource {
    var failure: Throwable? = null

    override suspend fun fetchTodos(): List<TodoDto> {
        failure?.let { throw it }
        return todos
    }
}

/** 불린 횟수를 세고, [failure]가 있으면 던진다. */
class SpyLoadTodosUseCase : LoadTodosUseCase {
    var failure: Throwable? = null
    var calls: Int = 0
        private set

    override suspend fun execute() {
        calls += 1
        failure?.let { throw it }
    }
}

/** [todos]에 값을 넣으면 구독자가 받는다. 처음에는 아무것도 보내지 않는다. */
class StubObserveTodosUseCase : ObserveTodosUseCase {
    val todos: MutableStateFlow<List<Todo>?> = MutableStateFlow(null)

    override fun execute(): Flow<List<Todo>> = todos.filterNotNull()
}

/** 받은 id를 [received]에 쌓는다. */
class SpyToggleTodoUseCase : ToggleTodoUseCase {
    val received = mutableListOf<Int>()

    override suspend fun execute(id: Int) {
        received += id
    }
}

/** 정해 둔 [result]를 돌려주고 받은 텍스트를 [received]에 쌓는다. */
class SpyAddTodosUseCase(var result: AddTodosResult = AddTodosResult.Added(added = 0, skipped = 0)) : AddTodosUseCase {
    val received = mutableListOf<String>()

    override suspend fun execute(text: String): AddTodosResult {
        received += text
        return result
    }
}
