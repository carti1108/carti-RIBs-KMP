package com.carti.ribs.samples.login

import com.carti.ribs.RibState
import com.carti.ribs.ViewHost

/**
 * 플랫폼 진입점. 플랫폼이 구현한 [RootDependency]를 받아 루트 RIB을 만들고, [start]/[stop]으로 트리를 시작하고 끝낸다.
 * 생명주기 호출은 메인 스레드에서 한다(ADR-0005).
 * [initialTodos]는 로그인할 때마다 할 일 목록의 처음 상태다. render 비용 실측처럼 목록 크기를 바꿀 때만 넘긴다.
 */
class LoginApp(dependency: RootDependency, initialTodos: List<Todo>) {
    private val router: RootRouter = RootBuilder(dependency, initialTodos).build()

    /** Obj-C로는 기본 인자가 나가지 않아 Swift가 쓰는 생성자를 따로 둔다. */
    constructor(dependency: RootDependency) : this(dependency, TodoStore.SAMPLE_TODOS)

    /** [savedState]는 이전 실행에서 [saveState]가 돌려준 문자열이다. 없으면 처음부터 시작한다. */
    fun start(host: ViewHost<RootViewControllable>, savedState: String? = null) {
        router.launch(host, savedState?.let(RibState::decodeFromString))
    }

    /** 플랫폼 상태 저장소에 넣을 문자열(ADR-0008). */
    fun saveState(): String = router.saveInstanceState().encodeToString()

    /** 시스템 뒤로 가기. 트리가 처리하면 true, 아니면 플랫폼 기본 동작을 따른다. */
    fun handleBackPress(): Boolean = router.handleBackPress()

    fun stop() {
        router.shutdown()
    }
}
