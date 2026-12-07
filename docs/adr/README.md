# ADR (Architecture Decision Records)

설계 결정의 기록이다. 결정이 바뀌면 기존 ADR은 고치지 않고 새 ADR을 쓴 뒤, 옛 ADR의 상태만 `대체됨 (→ ADR-<번호>)`으로 바꾼다.

## 규칙

- 파일 하나에 ADR 하나. 이름은 `ADR-<네 자리 번호>-<영문-슬러그>.md`.
- 번호는 프로젝트 전체 순번이고 재사용하지 않는다.
- "고려했던 대안"이 없는 ADR은 쓰지 않는다.
- 상태: `제안` / `채택` / `폐기` / `대체됨 (→ ADR-<번호>)`.

## 틀

```markdown
### ADR-<번호> <제목>
- 상태: 채택
- 날짜: YYYY-MM-DD
- 배경: 왜 지금 이걸 정해야 했는가
- 결정: 무엇을 하기로 했는가 (방향, 한두 문장)
- 고려했던 대안: 다른 선택지와 기각한 이유
- 결과: 이득과 비용/제약 둘 다
- 관련: 관련 ADR, 문서, 커밋
```

## ADR 목록

| 번호 | 제목 | 상태 | 날짜 |
|---|---|---|---|
| [ADR-0001](ADR-0001-uber-ribs-android-as-reference.md) | Uber RIBs Android를 원본으로 삼는다 | 대체됨 (→ ADR-0010) | 2026-11-09 |
| [ADR-0002](ADR-0002-coroutines-instead-of-rx.md) | Rx 대신 코루틴/Flow를 쓴다 | 채택 | 2026-11-09 |
| [ADR-0003](ADR-0003-manual-component-di.md) | 수동 Component/Dependency로 DI한다 | 채택 | 2026-11-09 |
| [ADR-0004](ADR-0004-opaque-view-controllable.md) | 공유 코드는 불투명한 ViewControllable만 안다 | 채택 | 2026-11-09 |
| [ADR-0005](ADR-0005-single-thread-lifecycle.md) | 생명주기 호출은 단일 스레드로 제한한다 | 채택 | 2026-11-09 |
| [ADR-0006](ADR-0006-swift-bridge-via-view-interfaces.md) | Swift 연동은 뷰 인터페이스 호출로 하고 Flow 브리지 도구를 쓰지 않는다 | 대체됨 (→ ADR-0021) | 2026-11-10 |
| [ADR-0007](ADR-0007-injected-main-thread-check.md) | 메인 스레드 검사는 플랫폼이 주입한 검사기로 생명주기 진입점에서 한다 | 채택 | 2026-11-10 |
| [ADR-0008](ADR-0008-ribstate-string-encoding.md) | RibState는 허용 타입을 제한하고 문자열 하나로 저장한다 | 채택 | 2026-11-10 |
| [ADR-0009](ADR-0009-web-bridge-via-kotlin-view-store.md) | 웹(React) 연동은 Kotlin이 뷰 인터페이스를 구현하고 화면 상태 저장소를 내보낸다 | 채택 | 2026-11-12 |
| [ADR-0010](ADR-0010-uber-ribs-ios-as-reference.md) | Uber RIBs-iOS를 원본으로 삼는다 | 채택 | 2026-11-13 |
| [ADR-0011](ADR-0011-pure-view-and-adapter.md) | 샘플 플랫폼 뷰는 순수 뷰와 어댑터로 나눈다 | 채택 | 2026-11-25 |
| [ADR-0012](ADR-0012-sample-todo-data-layer.md) | multi-feature 샘플의 데이터 계층은 `todo-data` 모듈에 두고 JSON은 kotlinx.serialization으로 읽는다 | 채택(모듈 자리는 ADR-0029가 대체) | 2026-11-26 |
| [ADR-0013](ADR-0013-ktor-http-transport.md) | HTTP 전송은 Ktor 클라이언트 하나로 구현하고 엔진은 타깃별 의존성으로 고른다 | 채택 | 2026-11-26 |
| [ADR-0014](ADR-0014-write-requests-auth-problem-details.md) | 쓰기 요청·인증 헤더·상태 분류는 공유 데이터 계층이 하고, 전송은 받은 요청을 그대로 보낸다 | 채택(모듈 자리는 ADR-0029가 대체) | 2026-11-26 |
| [ADR-0015](ADR-0015-unauthorized-path-and-token-refresh.md) | 401은 저장소 오류 `Unauthorized`로 피처에 올리고, 토큰 갱신은 `BearerTokenTransport`가 한 번만 한다 | 채택 | 2026-11-26 |
| [ADR-0016](ADR-0016-platform-input-as-view-action.md) | 클립보드·파일 같은 플랫폼 입력은 뷰가 다루고, 결과 하나만 뷰 동작으로 넘긴다 | 채택 | 2026-11-26 |
| [ADR-0017](ADR-0017-platform-capabilities-as-shell-capabilities.md) | 플랫폼 기능은 `expect/actual`이 아니라 셸 기능으로 두고, 코어는 suspend 인터페이스로 부른다 | 채택(Swift 콜백 경로는 ADR-0021·0023이 대체) | 2026-12-02 |
| [ADR-0018](ADR-0018-shell-call-recorder.md) | 셸 기능 테스트는 범용 기록기 `ShellCallRecorder`와 기능별 기록용 가짜로 한다 | 채택 | 2026-12-02 |
| [ADR-0019](ADR-0019-ribs-channel-wire-codec.md) | wire v1 채널은 `ribs-channel` 모듈에 두고, 값 코덱은 SerialDescriptor를 읽는 전용 Encoder/Decoder로 만든다 | 채택(일부 ADR-0020이 대체) | 2026-12-02 |
| [ADR-0020](ADR-0020-kotlin-wire-type-table.md) | Kotlin 계약 타입은 중립 이름 표를 따르고, `kind`는 타입 이름에서 만들며, 스키마는 `WireSchema`가 쓴다 | 채택 | 2026-12-03 |
| [ADR-0021](ADR-0021-ios-boundary-via-channel.md) | iOS·macOS 경계를 wire 채널과 스키마에서 생성한 Swift 타입으로 바꾼다 | 채택 | 2026-12-03 |
| [ADR-0022](ADR-0022-schema-version-3-and-per-repo-spec.md) | 스키마 JSON은 version 3(`slots`)을 내고, carti-RIBs-Swift와는 번호가 같을 때만 호환을 약속한다 | 채택(결정 3은 ADR-0024가 대체) | 2026-12-03 |
| [ADR-0023](ADR-0023-shell-calls-over-channel.md) | 채널로 부르는 셸 기능은 wire 성공·오류 타입을 따로 선언하고, 기능마다 어댑터가 ADR-0017 결과로 바꾼다 | 채택 | 2026-12-03 |
| [ADR-0024](ADR-0024-own-wire-spec-and-fixtures.md) | wire 명세와 픽스처는 이 레포가 가지고, carti-RIBs-Swift 파일은 기준으로 삼지 않는다 | 채택 | 2026-12-03 |
| [ADR-0025](ADR-0025-swift-shell-generator.md) | iOS·macOS 셸의 Swift 타입은 이 레포의 생성기(`ribs-swift-gen`)가 스키마 JSON에서 만든다 | 채택 | 2026-12-04 |
| [ADR-0026](ADR-0026-rib-views-over-channel.md) | 채널로 그리는 RIB 뷰는 공유 코드가 `ChannelView`를 상속해 뷰 계약을 구현한다 | 채택(결정 2·4는 ADR-0027이 대체) | 2026-12-04 |
| [ADR-0027](ADR-0027-state-action-view-contracts.md) | 뷰 계약은 "상태 하나 + sealed 액션 + 타입 있는 슬롯"으로 통일하고, 그 타입을 그대로 wire 타입으로 쓴다 | 채택 | 2026-12-04 |
| [ADR-0028](ADR-0028-shared-view-contract-concepts.md) | 뷰 계약의 개념을 carti-RIBs-Swift와 함께 지키고, 이름은 각 레포 관용을 따른다 | 채택 | 2026-12-04 |
| [ADR-0029](ADR-0029-microfeature-clean-architecture-modules.md) | multi-feature 샘플을 화면 µFeature와 `core/{domain,data,infrastructure,testing}/<영역>` 계층 모듈로 나눈다 | 채택 | 2026-12-07 |
