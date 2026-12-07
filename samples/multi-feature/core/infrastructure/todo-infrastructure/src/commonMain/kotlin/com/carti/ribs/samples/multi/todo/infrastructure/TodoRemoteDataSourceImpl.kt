package com.carti.ribs.samples.multi.todo.infrastructure

import com.carti.ribs.samples.multi.network.HttpTransport
import com.carti.ribs.samples.multi.todo.data.TodoDto
import com.carti.ribs.samples.multi.todo.data.TodoRemoteDataSource
import com.carti.ribs.samples.multi.todo.data.TodoRemoteException

/** [TodoApiClient]로 [TodoRemoteDataSource]를 구현한다. 401만 따로 두고 나머지 API 실패는 [TodoRemoteException.Failed]다. */
class TodoRemoteDataSourceImpl(private val client: TodoApiClient) : TodoRemoteDataSource {
    constructor(transport: HttpTransport, baseUrl: String) : this(TodoApiClient(transport, baseUrl))

    override suspend fun fetchTodos(): List<TodoDto> = try {
        client.fetchTodos()
    } catch (e: TodoApiException.Unauthorized) {
        throw TodoRemoteException.Unauthorized(e.message.orEmpty(), e)
    } catch (e: TodoApiException) {
        throw TodoRemoteException.Failed(e.message.orEmpty(), e)
    }
}
