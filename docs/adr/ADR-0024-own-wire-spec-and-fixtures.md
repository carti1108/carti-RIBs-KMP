### ADR-0024 wire 명세와 픽스처는 이 레포가 가지고, carti-RIBs-Swift 파일은 기준으로 삼지 않는다
- 상태: 채택
- 날짜: 2026-12-03
- 배경:
  - 이 레포에는 wire 형식 명세가 없었다. `docs/wire-contract.md`와 `ribs-channel` KDoc이 carti-RIBs-Swift `docs/wire-format.md`를 기준으로 가리켰다.
  - `fixtures/wire/`는 carti-RIBs-Swift `Fixtures/wire/`의 복사본이다. README가 "고치지 않는다, 원본이 바뀌면 통째로 다시 복사한다"고 정했다(ADR-0019, ADR-0022 결정 3). 스키마 스냅숏도 Swift `bridge-gen` 출력을 정답으로 두었다.
  - 그래서 Swift 쪽 문서나 픽스처가 바뀌면, 이 레포 코드는 그대로인데도 이 레포의 규칙이 바뀐 셈이 됐다.
  - carti-RIBs-Swift ADR-0042와 이 레포 ADR-0022는 "명세·픽스처는 레포마다 가지고, 번호가 같을 때만 호환을 약속한다"고 정했지만, 이 레포는 아직 자기 명세가 없었다.
  - 이 레포가 iOS 셸용 Swift 생성기를 직접 만들기로 했다(#31). 생성기가 따를 기준이 이 레포 안에 있어야 한다.
- 결정:
  1. wire 형식의 기준은 이 레포 `docs/wire-format.md`와 `docs/schema-json.md`다. `wire-contract.md`(Kotlin 계약 쓰는 법)와 `ribs-channel` KDoc은 이 문서를 가리킨다. carti-RIBs-Swift는 같은 `v`·`version`을 말하는 다른 구현으로만 언급한다.
  2. `fixtures/wire/`는 이 레포의 테스트 데이터다. 처음 출처(carti-RIBs-Swift 커밋)는 기록으로 남기지만, 이 레포 명세에 맞게 고치고 더할 수 있다. 상대 레포가 바뀌어도 다시 복사하지 않는다.
  3. `fixtures/wire/schema/Sample.json`(carti-RIBs-Swift `--schema-out` 출력)은 정답이 아니라 호환 확인용 입력이다. `WireSchemaTest`는 번호가 같은 다른 구현의 스키마와 구현 전용 필드를 빼고 같은지를 본다. 번호가 같은 동안만 유지하고, 상대가 번호를 올리면 이 레포가 따라갈 때 새로 받는다.
  4. 형식을 바꾸는 결정은 이 레포 ADR로 쓰고 `wire-format.md` 변경 기록에 적는다. 번호를 올리면 상대 레포에 이슈를 연다(ADR-0022).
- 고려했던 대안:
  (1) carti-RIBs-Swift 문서를 계속 기준으로 두기: 문서를 두 번 쓰지 않는다. 대신 이 레포 규칙이 다른 레포 일정에 묶이고, 이 레포에만 있는 규칙(`@WireRawString`, 액션 처리 중 `receive` 금지, `ShellTransportException`)을 적을 곳이 없다. 이 레포가 만드는 Swift 생성기(#31)도 다른 레포 문서를 따라야 한다. 기각.
  (2) 두 레포가 함께 쓰는 명세 레포: 기준이 하나다. 대신 형식을 바꿀 때마다 세 레포를 맞춰야 하고, 구현이 둘뿐이라 관리 비용이 이득보다 크다. carti-RIBs-Swift ADR-0042도 같은 이유로 기각했다. 기각.
  (3) 스키마 스냅숏 비교 테스트를 없애기: 상대 파일과 완전히 끊긴다. 대신 같은 번호에서 서로 읽을 수 있는지를 확인할 방법이 없어진다. 비교는 남기되 정답이 아니라 호환 확인으로 둔다.
- 결과:
  - 이 레포 명세에 carti-RIBs-Swift와 다른 점이 드러난다. 지금 하나 있다: carti-RIBs-Swift 코어는 셸이 `send` 처리 중에 `receive`를 불러도 큐에 넣어 처리하지만, 이 레포 `WireChannel`은 액션 처리 중 `receive`를 계약 위반으로 본다. carti-RIBs-Swift가 만든 셸이 재진입하면 실패한다.
  - 명세 변경을 리뷰할 곳이 이 레포 문서 diff 하나가 된다.
- 관련: ADR-0019, ADR-0020, ADR-0022, ADR-0023, 이슈 #31, carti-RIBs-Swift ADR-0042
