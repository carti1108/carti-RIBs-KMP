package com.carti.ribs.samples.multi.todo.domain

import kotlinx.coroutines.flow.Flow

/** 할 일 목록의 진실의 원천. 구현은 todo-data에 있다. 수명은 인스턴스를 만든 RIB을 따른다(ADR-0029). */
interface TodoRepository {
    /** 불러온 목록. [refresh]가 처음 성공한 뒤부터 받고, 바뀔 때마다 다시 받는다. */
    fun observeTodos(): Flow<List<Todo>>

    /** 원격에서 목록을 다시 가져온다. 실패하면 [TodoException.Unavailable]이나 [TodoException.Unauthorized]를 던진다. */
    suspend fun refresh()

    /** [id]의 완료 여부를 뒤집는다. 불러온 목록에 없는 id는 계약 위반이다. */
    suspend fun toggle(id: Int)

    /** [titles]를 완료하지 않은 할 일로 목록 끝에 더한다. 불러오기 전이면 [TodoException.NotLoaded]를 던진다. */
    suspend fun add(titles: List<String>)
}
