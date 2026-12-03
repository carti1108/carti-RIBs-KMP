### ADR-0022 스키마 JSON은 version 3(`slots`)을 내고, carti-RIBs-Swift와는 번호가 같을 때만 호환을 약속한다
- 상태: 채택 (결정 3의 픽스처 복사본 규칙은 ADR-0024가 대체)
- 날짜: 2026-12-03
- 배경:
  - `WireSchema`는 carti-RIBs-Swift `--schema-out`과 같은 형식으로 `version: 2`, `features[].hasChildSlots`(bool)를 냈다(ADR-0020).
  - carti-RIBs-Swift #46(ADR-0041)이 `hasChildSlots`를 `slots`(슬롯 이름 배열, wire `mount.slot` 값)로 바꾸면서 번호를 2로 두었다. 같은 version 2가 두 형식을 뜻하게 됐다.
  - carti-RIBs-Swift ADR-0042(#51, PR #62)가 번호를 3으로 올리고 다음을 정했다. 명세와 픽스처는 레포마다 따로 가진다. 호환은 wire `v`와 스키마 `version`이 같을 때만 약속한다. 먼저 바꾸는 쪽이 번호를 올리고 상대 레포에 이슈를 연다. Swift `--schema-in`은 version 3만 받는다.
  - 이 레포 이슈 #24가 그 후속이다.
- 결정:
  1. `WireSchema.VERSION`을 3으로 올린다. `WireSchema.Feature.hasChildSlots: Boolean`을 `slots: List<String>`(기본값 빈 목록)으로 바꾸고, 스키마에는 `features[].slots`를 쓴다. 비었거나 겹치는 슬롯 이름은 `require`로 실패한다.
  2. carti-RIBs-Swift ADR-0042의 호환 규칙을 이 레포도 따른다.
     - 같은 번호 안에서는 선택 필드만 더한다. 필드를 지우거나 이름·타입·뜻을 바꾸면 번호를 올린다.
     - 이 레포가 먼저 바꾸면 이 레포가 번호를 올리고 carti-RIBs-Swift에 이슈를 연다.
  3. `fixtures/wire/`는 계속 carti-RIBs-Swift 출력의 복사본으로 두고 테스트 입력으로 쓴다. 파일 동일성을 CI로 검사하지 않는다. 같은 번호를 말하는지는 `WireSchemaTest`와 픽스처 테스트가 확인한다.
- 고려했던 대안:
  (1) `hasChildSlots`를 유지하고 `slots`를 함께 낸다: 3을 내면서 2의 필드를 남기면 번호 하나에 형식 하나라는 약속이 흐려진다. Swift `--schema-in`도 `hasChildSlots`를 읽지 않는다. 기각.
  (2) `slots`를 `Set<String>`으로 받는다: 배열 순서는 생성물 순서가 되므로(carti-RIBs-Swift `docs/schema-json.md`) 선언 순서를 지켜야 한다. 겹침은 `require`로 막는다. 기각.
  (3) 명세 파일을 carti-RIBs-Swift 고정 커밋으로 참조하거나 CI로 동일성을 검사한다: carti-RIBs-Swift ADR-0042가 기각한 이유와 같다. 이 레포에만 있는 규칙(`@WireRawString`)을 적을 자리가 없고, 한쪽을 고칠 때마다 다른 레포 CI가 깨진다.
- 결과:
  - Kotlin 스키마를 Swift `bridge-gen --schema-in`에 넣을 수 있다. 이 레포 #11에 필요한 Swift 셸 타입 출력은 #62 범위 밖이라 carti-RIBs-Swift에 따로 이슈가 필요하다.
  - `WireSchema.Feature` 생성자가 바뀌어 공개 API가 호환되지 않는다. 아직 `ribs-channel` 밖에서 쓰는 곳은 없다.
  - wire 메시지 `v`는 1 그대로다.
- 관련: ADR-0019, ADR-0020, ADR-0021, 이슈 #24, carti-RIBs-Swift ADR-0041·ADR-0042, #46·#51
