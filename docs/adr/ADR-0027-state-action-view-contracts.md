### ADR-0027 뷰 계약은 "상태 하나 + sealed 액션 + 타입 있는 슬롯"으로 통일하고, 그 타입을 그대로 wire 타입으로 쓴다
- 상태: 채택
- 날짜: 2026-12-04
- 배경:
  - ADR-0021이 채택돼 iOS·macOS 기본 경로가 wire 채널이 됐다. 채널 단위는 "화면 상태 전체 스냅숏 + 액션"이다(`docs/wire-format.md`).
  - 지금 뷰 계약은 화면마다 모양이 다르다. 표시 메서드가 여럿(`showTodos(todos)`, `showTodo(title, isDone)`)이고, 입력은 리스너 메서드 여럿(`didTapLogin(rawName)`)이며, 자식 자리는 계약마다 `showScreen`·`hideScreen` 같은 메서드다.
  - 그래서 채널 경로에서는 화면마다 다음을 손으로 쓴다(ADR-0026, `samples/login-channel`). 화면 하나에 40~60줄이다.
    - wire 상태·액션 타입(계약 상태와 별도로 한 벌 더)
    - 계약 메서드 → wire 상태, wire 액션 → 리스너 메서드 변환
    - 자식 뷰 → 슬롯 이름 변환
  - ADR-0026 대안 4("뷰 계약을 sealed 액션 하나로")는 "채널 경로가 아직 비교 중"이라는 이유로 보류했다. 그 이유가 ADR-0021 채택으로 사라졌다.
  - carti-RIBs-Swift(화면 액션은 연관값 enum 하나)와 KeyManage(`handle(action: XxxViewAction)`)도 같은 모양이다.
- 결정:
  1. `ribs-core`에 공통 뷰 계약을 둔다.
     - `StateView<S, A> : Presentable, ViewControllable`
       - `render(state: S)`: 화면 상태 전체를 한 번에 그린다.
       - `var actions: ActionListener<A>?`: 인터랙터 활성 구간에만 설정된다. 비활성이면 `null`이라 입력이 무시된다.
     - `fun interface ActionListener<A> { fun onAction(action: A) }`
     - `SlotView<S, A, Slot : Enum<Slot>> : StateView<S, A>`: 자식 화면을 둘 수 있는 계약.
       - `show(child: ViewControllable, slot: Slot)`, `hide(child: ViewControllable)`
       - 슬롯은 계약마다 `enum class`로 선언한다(예: `LoggedInSlot { list, detail }`). 라우터는 슬롯을 타입으로 고른다.
  2. 피처 계약은 이 인터페이스의 typealias다. 예: `typealias LoggedOutViewContract = StateView<LoggedOutViewState, LoggedOutViewAction>`.
     - 상태는 `@Serializable data class`, 액션은 `@Serializable sealed interface`다. 이 타입이 그대로 wire 타입이다(ADR-0020 타입 표).
     - 계약을 쓰는 api 모듈은 kotlinx.serialization 플러그인만 쓰고 `ribs-channel`에는 의존하지 않는다.
  3. 인터랙터는 `didBecomeActive`에서 `presenter.actions = ActionListener(::handle)`처럼 설정하고, `willResignActive`에서 `null`로 지운다. 액션은 `when`으로 망라해 처리한다.
  4. `ribs-channel`에 범용 `StateChannelView<S, A>`·`SlotChannelView<S, A, Slot>`을 둔다. 직렬화기와 계약 이름만 받아 어떤 계약이든 구현한다. 화면별 `XxxChannelView`와 wire 타입 복사는 없앤다. 스키마 `features[].slots`는 슬롯 enum의 이름에서 나온다.
  5. 플랫폼 뷰(Android Compose, 웹 Kotlin/JS)도 같은 계약을 구현한다. 상태를 그리고 `actions?.onAction(…)`을 부른다. 자식 슬롯을 어떻게 보일지(상세가 목록을 가리는지 등)는 플랫폼 뷰가 정한다.
  6. Obj-C 헤더 경로 샘플(`samples/ios-login`, multi-feature `ios/`)은 계약을 옮길 때 함께 정리한다(#41의 5번). 제네릭 계약은 Obj-C 헤더에서 타입을 잃으므로 이 경로에는 맞지 않는다. iOS는 채널 경로만 남는다.
- 고려했던 대안:
  (1) KSP로 지금 계약에서 wire 타입과 `XxxChannelView`를 생성하기: 기존 계약과 플랫폼 코드를 바꾸지 않는다. 대신 KSP 의존성과 프로세서 모듈이 생기고, 여러 표시 메서드를 상태 필드로 합치는 규칙과 슬롯 표시 애너테이션을 따로 정해야 한다. wire 타입이 계약 타입과 따로 논다. 기각.
  (2) 손으로 쓰되 도우미·DSL로 줄이기: 변화가 가장 작다. 대신 두 벌 구조가 남고 절반 정도만 준다. 기각.
  (3) 계약 인터페이스를 typealias가 아니라 화면마다 빈 인터페이스로 두기(`interface LoggedOutViewContract : StateView<…>`): 이름 있는 타입이라 Obj-C 헤더에 나온다. 대신 범용 `StateChannelView`가 화면마다 다른 인터페이스를 구현할 수 없어 다시 화면별 클래스가 필요하다. 기각.
  (4) 슬롯을 문자열로 두기: 단순하다. 대신 라우터가 오타를 컴파일러로 잡지 못하고, 스키마 `slots`를 따로 적어야 한다. 기각.
- 결과:
  - 채널 경로의 화면별 코드가 없어진다. 새 화면은 상태·액션·(필요하면) 슬롯 enum과 인터랙터만 쓴다.
  - 모든 피처 계약, 인터랙터, Android·웹 뷰 구현을 바꾼다. 샘플 하나씩(login → multi-feature) 옮긴다.
  - ADR-0011(순수 뷰와 어댑터)의 어댑터는 "계약 메서드 → 순수 뷰" 대신 "상태 → 순수 뷰, 콜백 → 액션"이 된다. 순수 뷰 규칙은 그대로다.
  - ADR-0026은 결정 2·4(리스너 setter로 활성, 액션 → 리스너 메서드 변환)가 이 ADR로 대체된다. 활성은 `actions` setter가, 액션은 인터랙터가 직접 받는다.
  - 상태 하나에 화면 전체를 담으므로 큰 목록 화면은 render 비용이 커진다(ADR-0021 남은 위험과 같음).
- 관련: ADR-0006, ADR-0011, ADR-0020, ADR-0021, ADR-0026, 이슈 #41
