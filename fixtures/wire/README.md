# wire v1 공용 픽스처 (복사본)

carti-RIBs-Swift `Fixtures/wire/`의 복사본이다(ADR-0019, ADR-0020). 원본 설명은 그쪽 `Fixtures/wire/README.md`에 있다.

- 출처: https://github.com/carti1108/carti-RIBs-Swift/tree/b2f22391e4ab8789c32a412429e1b5bbb265e028/Fixtures/wire
- 출처 커밋: `b2f22391e4ab8789c32a412429e1b5bbb265e028`
- `schema/Sample.json`은 Fixtures 밖의 `Tests/BridgeGenFixtures/Snapshots/schema.json`이다. 같은 계약의 Swift `--schema-out` 결과다. 스키마 version 3(`slots`)을 담은 커밋 `f6de81e94172ffe2a2de6ff3a622e6aa8c7e668d`(carti-RIBs-Swift PR #62)에서 복사했다(ADR-0022).
- 원본 레포와 파일 동일성은 검사하지 않는다. 스키마 `version`·wire `v`가 같은지를 테스트로 확인한다(carti-RIBs-Swift ADR-0042, 이 레포 ADR-0022).
- 파일은 고치지 않는다. 원본이 바뀌면 새 커밋에서 통째로 다시 복사하고 위 커밋을 바꾼다. 차이는 이 레포 diff로 검토한다.

`ribs-channel`의 `generateWireFixtures` 태스크가 이 폴더를 commonTest용 Kotlin 상수(`WireFixtures`)로 만든다. JS·Native 테스트는 파일을 읽을 수 없어서다.

| 폴더 | 확인하는 것 |
|---|---|
| `values/` | 디코딩한 뒤 다시 인코딩하면 원본과 같은 JSON 값 |
| `invalid/` | 항목마다 디코딩 실패 |
| `envelopes/` | 채널 메시지 여섯 종류 왕복 |
| `schema/` | Kotlin `WireSchema`가 같은 계약에서 만든 스키마와 비교(Swift 전용 필드 `interfaceModule`·`label`은 빼고) |
