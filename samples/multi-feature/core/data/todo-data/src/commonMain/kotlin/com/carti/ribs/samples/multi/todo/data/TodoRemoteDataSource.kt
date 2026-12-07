package com.carti.ribs.samples.multi.todo.data

import com.carti.ribs.samples.multi.todo.domain.Todo
import kotlinx.serialization.Serializable

/** 서버 응답의 할 일 모양. 서버 필드 이름(`done`)이 Domain으로 새지 않게 따로 둔다. */
@Serializable
data class TodoDto(val id: Int, val title: String, val done: Boolean) {
    fun toDomain(): Todo = Todo(id = id, title = title, isDone = done)
}

/** 원격 할 일 목록. 구현은 todo-infrastructure에 있다(Infrastructure → Data). 취소는 감싸지 않는다. */
interface TodoRemoteDataSource {
    /** 실패하면 [TodoRemoteException]을 던진다. */
    suspend fun fetchTodos(): List<TodoDto>
}

/** [TodoRemoteDataSource]의 실패. Repository가 다르게 다루는 것만 나눈다. */
sealed class TodoRemoteException(message: String, cause: Throwable?) : Exception(message, cause) {
    /** 인증이 거절됐다(401). */
    class Unauthorized(message: String, cause: Throwable? = null) : TodoRemoteException(message, cause)

    /** 그 밖의 실패. 응답 없음, 2xx가 아닌 상태, 읽을 수 없는 본문. */
    class Failed(message: String, cause: Throwable? = null) : TodoRemoteException(message, cause)
}
