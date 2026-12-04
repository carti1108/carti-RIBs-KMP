### ADR-0026 채널로 그리는 RIB 뷰는 공유 코드가 `ChannelView`를 상속해 뷰 계약을 구현한다
- 상태: 채택 (결정 2·4는 ADR-0027이 대체)
- 날짜: 2026-12-04
- 배경:
  - RIB 뷰는 `Dependency.makeXxxView()`가 돌려주는 뷰 계약(`XxxPresentable`·`XxxViewControllable`) 구현이다. 지금은 플랫폼(Swift·Compose·React)이 구현한다(ADR-0006, ADR-0011).
  - ADR-0021(제안)은 iOS·macOS를 채널로 옮기자고 했다. 그러면 Swift는 생성 타입과 `ChannelStore`로 화면만 그리고(#31), 뷰 계약 구현은 공유 코드에 있어야 한다.
  - 채널 화면(`ChannelScreen`, #26)은 "활성이고 배치됐을 때 `mount`"한다. RIB에서 활성은 인터랙터 활성 구간이고, 배치는 라우터가 자식 뷰를 보이거나 숨기는 것이다. 이 둘을 잇는 규칙이 없었다.
  - carti-RIBs-Swift는 같은 문제를 플랫폼 화면이 `listener`를 받을 때 `setActive`를 부르게 해서 풀었다(Swift ADR-0045 템플릿).
- 결정:
  1. `ribs-channel`에 `ChannelView<S, A>`(추상 클래스, `ViewControllable`)를 둔다. 채널로 그리는 RIB 뷰는 공유 코드에서 이것을 상속해 뷰 계약을 구현한다. 생성자에서 채널 화면을 하나 만든다.
  2. 활성: 뷰 계약의 `listener` setter가 `setActive(listener != null)`을 부른다. 리스너는 `didBecomeActive`에서 붙고 `willResignActive`에서 떨어지므로 인터랙터 활성 구간과 같다. 리스너가 없는 뷰는 `init`에서 `setActive(true)`를 부른다.
  3. 배치: 부모 뷰의 `ViewControllable` 메서드가 `showChild(child, slot)`·`hideChild(child)`를 부른다. 슬롯은 부모 계약이 선언한 이름이다. 맨 위 화면은 `ChannelViewHost`(`ViewHost`)가 놓는다.
  4. 액션: 셸에서 온 액션은 `onAction`으로 오고, 구현이 리스너 메서드로 바꾼다. 뷰 계약(리스너 메서드)은 바꾸지 않는다.
  5. `hideChild`와 `ChannelViewHost.hide`는 화면을 닫는다. 숨긴 뷰를 다시 보이면 계약 위반이다. 다시 붙일 때는 Builder로 새로 만든다.
  6. `ribs-channel`이 `ribs-core`에 의존한다(`api`). `ribs-core`는 바뀌지 않는다.
- 고려했던 대안:
  (1) 인터랙터 생명주기를 직접 구독해 활성을 정하기(예: `Interactor`에 훅 추가): 리스너 규칙에 기대지 않는다. 대신 `ribs-core`에 채널용 훅이 생기고, 뷰가 인터랙터를 알아야 한다. 리스너는 이미 모든 뷰 계약이 활성 구간에만 붙이므로 같은 정보다. 기각.
  (2) 라우터 attach/detach에서 배치까지 자동으로 하기: 부모 뷰 메서드를 손으로 쓰지 않는다. 대신 어느 슬롯에 둘지는 부모 뷰가 정하는 것이라 라우터가 알 수 없고, `ribs-core` 라우터를 바꿔야 한다. 기각.
  (3) 숨긴 화면을 닫지 않고 남기기: 같은 뷰를 다시 보일 수 있다. 대신 Kotlin 공통 코드에는 약한 참조가 없어 버린 뷰의 화면이 채널에 계속 남는다. RIB은 다시 붙일 때 보통 Builder로 새로 만들므로 닫는다.
  (4) 뷰 계약 자체를 sealed 액션 하나(`handle(action)`)로 바꾸기: 채널 액션과 1:1이 된다. 대신 이미 있는 모든 뷰 계약과 플랫폼 구현을 바꿔야 한다. 채널 경로는 아직 비교 중이므로(ADR-0021) 기존 계약을 그대로 둔다.
- 결과:
  - 채널 경로의 RIB마다 `XxxChannelView`(상태·액션 wire 타입과 액션 → 리스너 변환)를 손으로 쓴다. 생성은 채널 경로가 채택된 뒤에 본다.
  - 같은 RIB을 Obj-C 헤더 경로(플랫폼 뷰)와 채널 경로(`ChannelView`) 둘 다로 그릴 수 있다. `Dependency`가 어느 뷰를 만들지 정한다.
- 관련: ADR-0006, ADR-0011, ADR-0021, ADR-0023, ADR-0025, 이슈 #11·#26
