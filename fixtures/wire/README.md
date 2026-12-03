# wire v1 픽스처

이 레포 [wire 명세](../../docs/wire-format.md)를 확인하는 테스트 데이터다. 이 레포가 가지고, 명세에 맞게 고치고 더한다(ADR-0024).

- 처음 출처: carti-RIBs-Swift `Fixtures/wire/`, 커밋 `b2f22391e4ab8789c32a412429e1b5bbb265e028`. 그 뒤 상대 레포가 바뀌어도 다시 복사하지 않는다.
- `schema/Sample.json`은 정답이 아니라 호환 확인용이다. 번호(스키마 `version` 3)가 같은 다른 구현(carti-RIBs-Swift `bridge-gen --schema-out`, 커밋 `b516f42af68cc05b364622981d64bfa48b1dba32`)이 같은 계약에서 쓴 스키마다. 상대가 번호를 올리면 이 레포가 따라갈 때 새로 받는다.

`ribs-channel`의 `generateWireFixtures` 태스크가 이 폴더를 commonTest용 Kotlin 상수(`WireFixtures`)로 만든다. JS·Native 테스트는 파일을 읽을 수 없어서다.

| 폴더 | 확인하는 것 |
|---|---|
| `values/` | 디코딩한 뒤 다시 인코딩하면 원본과 같은 JSON 값 |
| `invalid/` | 항목마다 디코딩 실패 |
| `envelopes/` | 채널 메시지 여섯 종류 왕복 |
| `schema/` | Kotlin `WireSchema`가 같은 계약에서 만든 스키마가 다른 구현의 스키마와 같은지(그 구현 전용 필드 `interfaceModule`·`label`은 빼고) |
