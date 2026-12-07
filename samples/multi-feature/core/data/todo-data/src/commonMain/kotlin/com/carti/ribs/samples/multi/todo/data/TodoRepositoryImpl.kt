package com.carti.ribs.samples.multi.todo.data

import com.carti.ribs.samples.multi.todo.domain.Todo
import com.carti.ribs.samples.multi.todo.domain.TodoException
import com.carti.ribs.samples.multi.todo.domain.TodoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/**
 * 원격에서 가져온 목록을 캐시에 두고, 토글·추가는 캐시만 바꾼다(서버에 보내지 않는다).
 * 401은 [TodoException.Unauthorized], 나머지 원격 실패는 [TodoException.Unavailable]이다(ADR-0015). 취소는 잡지 않는다.
 * 생명주기와 같은 단일 스레드에서 부른다고 가정한다(ADR-0005).
 */
class TodoRepositoryImpl(private val remote: TodoRemoteDataSource) : TodoRepository {
    private val todos = MutableStateFlow<List<Todo>?>(null)

    override fun observeTodos(): Flow<List<Todo>> = todos.filterNotNull()

    override suspend fun refresh() {
        val dtos = try {
            remote.fetchTodos()
        } catch (e: TodoRemoteException.Unauthorized) {
            throw TodoException.Unauthorized("할 일 목록 요청이 인증 거절됐다: ${e.message}", e)
        } catch (e: TodoRemoteException.Failed) {
            throw TodoException.Unavailable("할 일 목록을 가져오지 못했다: ${e.message}", e)
        }
        todos.value = dtos.map(TodoDto::toDomain)
    }

    override suspend fun toggle(id: Int) {
        val current = todos.value
        require(current != null && current.any { it.id == id }) { "Unknown todo id: $id" }
        todos.value = current.map { if (it.id == id) it.toggled() else it }
    }

    override suspend fun add(titles: List<String>) {
        val current = todos.value ?: throw TodoException.NotLoaded("목록을 불러오기 전에는 더하지 않는다")
        val firstId = (current.maxOfOrNull { it.id } ?: 0) + 1
        todos.value = current + titles.mapIndexed { index, title -> Todo(firstId + index, title, isDone = false) }
    }
}
