package com.carti.ribs.samples.multi.todo.domain

import kotlinx.coroutines.flow.Flow

/** 목록 화면의 처음 불러오기와 "다시 시도". */
interface LoadTodosUseCase {
    suspend fun execute()
}

/** 목록 화면이 구독한다. */
interface ObserveTodosUseCase {
    fun execute(): Flow<List<Todo>>
}

/** 항목을 눌러 완료 여부를 뒤집는다. 서버에는 보내지 않는다. */
interface ToggleTodoUseCase {
    suspend fun execute(id: Int)
}

/** 받은 텍스트 파일의 줄을 할 일로 더한다. 서버에는 보내지 않는다. */
interface AddTodosUseCase {
    suspend fun execute(text: String): AddTodosResult
}

sealed interface AddTodosResult {
    /** [added]개를 더했고, 한 번에 더할 수 있는 수를 넘은 [skipped]줄은 버렸다. */
    data class Added(val added: Int, val skipped: Int) : AddTodosResult

    /** 뒤이어 불러온 목록이 덮어쓰므로 불러오기 전에는 더하지 않는다. */
    data object NotLoaded : AddTodosResult
}

class LoadTodosUseCaseImpl(private val repository: TodoRepository) : LoadTodosUseCase {
    override suspend fun execute() {
        repository.refresh()
    }
}

class ObserveTodosUseCaseImpl(private val repository: TodoRepository) : ObserveTodosUseCase {
    override fun execute(): Flow<List<Todo>> = repository.observeTodos()
}

class ToggleTodoUseCaseImpl(private val repository: TodoRepository) : ToggleTodoUseCase {
    override suspend fun execute(id: Int) {
        repository.toggle(id)
    }
}

/** 줄마다 앞뒤 공백을 지우고 빈 줄을 건너뛴다. 한 번에 [MAX_TODOS_PER_ADD]개까지다. */
class AddTodosUseCaseImpl(private val repository: TodoRepository) : AddTodosUseCase {
    override suspend fun execute(text: String): AddTodosResult {
        val titles = text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
        val added = titles.take(MAX_TODOS_PER_ADD)
        try {
            repository.add(added)
        } catch (_: TodoException.NotLoaded) {
            return AddTodosResult.NotLoaded
        }
        return AddTodosResult.Added(added = added.size, skipped = titles.size - added.size)
    }

    companion object {
        const val MAX_TODOS_PER_ADD: Int = 100
    }
}
