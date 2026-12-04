### ADR-0028 뷰 계약의 개념을 carti-RIBs-Swift와 함께 지키고, 이름은 각 레포 관용을 따른다
- 상태: 채택
- 날짜: 2026-12-04
- 배경:
  - ADR-0027로 코어 계약(`StateView`/`SlotView`/`ActionListener`)과 범용 채널 화면(`StateChannelView`/`SlotChannelView`)을 두었다.
  - carti-RIBs-Swift가 ADR-0048에서 같은 개념을 들였다. 이름은 그 레포 관용(`StateViewContract`, `onAction`, `StateChannelViewControllable` 등)을 따른다.
  - wire와 스키마는 번호로 호환을 약속한다(ADR-0024). 뷰 계약에는 그런 약속이 없어서, 한쪽이 개념을 바꾸면 조용히 어긋난다.
- 결정:
  1. 다음 개념은 두 레포가 같이 지킨다.
     - 화면 상태 하나를 통째로 그린다.
     - 입력은 액션 하나로 받는다. 액션 받기는 인터랙터 활성 구간에만 설정된다.
     - 자식 화면은 타입 있는 슬롯에 놓는다. 슬롯 case 이름이 wire `mount.slot`과 스키마 `slots`가 된다.
     - 이 계약을 따르는 피처는 범용 채널 화면 하나로 구현한다.
  2. 이 가운데 하나를 바꾸면 바꾸는 쪽이 다른 레포에 이슈를 연다. 다른 레포는 자기 일정대로 따라온다.
  3. 타입과 메서드 이름은 각 레포 관용을 따른다. 대응 표를 `docs/upstream-comparison.md`에 둔다.

     | 개념 | KMP | Swift |
     |---|---|---|
     | 상태 계약 | `StateView` | `StateViewContract` |
     | 슬롯 계약 | `SlotView` | `SlotViewContract` |
     | 액션 받기 | `actions: ActionListener` | `onAction` 클로저 |
     | 자식 배치 | `show(child, slot)`, `hide(child)` | `show(_:in:)`, `hide(_:)` |
     | 범용 채널 화면 | `StateChannelView`, `SlotChannelView` | `StateChannelViewControllable`, `SlotChannelViewControllable` |
  4. 화면별 플랫폼 동작(예: 웹 브라우저 기록)은 범용 채널 클래스가 아니라 셸이 맡는다.
- 고려했던 대안:
  (1) Swift 쪽 ADR에만 적기: 문서가 하나로 끝난다. 대신 이 레포에서 개념을 바꿀 때 걸리는 규칙이 없다. 기각.
  (2) 공통 명세 파일을 두고 두 레포가 복사하기: 한 곳만 고치면 된다. 대신 ADR-0024가 기각한 파일 복사·동일성 검사가 다시 생긴다. 기각.
  (3) 이름까지 맞추기: 대응 표가 필요 없다. 대신 각 레포의 원본과 언어 관용에서 벗어난다. 기각.
- 결과:
  - 이 레포의 코드 변경은 없다.
  - Swift 쪽 구현이 들어오면 `docs/upstream-comparison.md`에 위 대응 표를 더한다.
- 관련: ADR-0024, ADR-0026, ADR-0027, carti-RIBs-Swift ADR-0048
