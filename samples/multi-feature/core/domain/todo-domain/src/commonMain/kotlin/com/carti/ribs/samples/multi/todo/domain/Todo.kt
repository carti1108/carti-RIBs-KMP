package com.carti.ribs.samples.multi.todo.domain

/** 할 일. 서버·화면 형식을 모른다. */
data class Todo(val id: Int, val title: String, val isDone: Boolean) {
    fun toggled(): Todo = copy(isDone = !isDone)
}

/** 할 일 영역의 실패. 화면이 다르게 다루는 것만 나눈다(ADR-0015). */
sealed class TodoException(message: String, cause: Throwable?) : Exception(message, cause) {
    /** 목록을 가져오지 못했다. 다시 시도할 수 있다. */
    class Unavailable(message: String, cause: Throwable? = null) : TodoException(message, cause)

    /** 인증이 거절됐다. 다시 시도해도 같으므로 다시 로그인해야 한다. */
    class Unauthorized(message: String, cause: Throwable? = null) : TodoException(message, cause)

    /** 목록을 불러오기 전에 바꾸려 했다. */
    class NotLoaded(message: String) : TodoException(message, null)
}
