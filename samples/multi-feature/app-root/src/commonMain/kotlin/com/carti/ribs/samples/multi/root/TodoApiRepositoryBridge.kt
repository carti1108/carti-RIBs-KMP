package com.carti.ribs.samples.multi.root

import com.carti.ribs.samples.multi.todo.TodoItem
import com.carti.ribs.samples.multi.todo.TodoRepository
import com.carti.ribs.samples.multi.todo.TodoRepositoryException
import com.carti.ribs.samples.multi.todo.data.TodoRemoteDataSource
import com.carti.ribs.samples.multi.todo.data.TodoRemoteException

/**
 * todo-impl이 아직 쓰는 `todo-api`의 [TodoRepository]를 Core의 [TodoRemoteDataSource]로 구현한다.
 * 401은 [TodoRepositoryException.Unauthorized], 나머지는 [TodoRepositoryException.Unavailable]이다(ADR-0015).
 */
// shortcut: 화면 Interactor가 UseCase만 받게 되면(이슈 #57 2단계) 이 다리와 todo-api의 TodoRepository를 지운다.
internal class TodoApiRepositoryBridge(private val remote: TodoRemoteDataSource) : TodoRepository {
    override suspend fun fetchTodos(): List<TodoItem> = try {
        remote.fetchTodos().map { TodoItem(id = it.id, title = it.title, isDone = it.done) }
    } catch (e: TodoRemoteException.Unauthorized) {
        throw TodoRepositoryException.Unauthorized("할 일 목록 요청이 인증 거절됐다: ${e.message}", e)
    } catch (e: TodoRemoteException.Failed) {
        throw TodoRepositoryException.Unavailable("할 일 목록을 가져오지 못했다: ${e.message}", e)
    }
}
