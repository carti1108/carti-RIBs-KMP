package com.carti.ribs

/** 뷰 → 인터랙터: 사용자 입력 하나(ADR-0027). 메인 스레드에서 불린다. */
public fun interface ActionListener<A> {
    public fun onAction(action: A)
}

/**
 * 화면 상태 하나를 그리고 입력을 액션 하나로 보내는 뷰 계약(ADR-0027). 피처 계약은 이것의 typealias다.
 * 예: `typealias LoggedOutViewContract = StateView<LoggedOutViewState, LoggedOutViewAction>`.
 *
 * - [render]는 화면 상태 전체를 한 번에 넘긴다. 플랫폼이 중간 상태를 그리지 않는다.
 * - [actions]는 인터랙터 활성 구간에만 설정된다(`didBecomeActive`에서 설정, `willResignActive`에서 `null`).
 *   `null`이면 입력은 버려진다. 채널 뷰는 이것이 설정된 동안만 화면을 올린다.
 * - 메인 스레드에서만 불린다(ADR-0005, ADR-0007).
 */
public interface StateView<S, A> : Presentable, ViewControllable {
    public var actions: ActionListener<A>?

    public fun render(state: S)
}

/**
 * 자식 화면을 둘 자리(슬롯)가 있는 [StateView]. 슬롯은 계약마다 `enum class`로 선언한다(예: `LoggedInSlot { list, detail }`).
 * 라우터가 자식을 붙일 때 [show], 뗄 때 [hide]를 부른다. 슬롯에 놓인 자식을 어떻게 보일지(겹칠지, 나란히 둘지)는 플랫폼 뷰가 정한다.
 */
public interface SlotView<S, A, Slot : Enum<Slot>> : StateView<S, A> {
    public fun show(child: ViewControllable, slot: Slot)

    public fun hide(child: ViewControllable)
}
