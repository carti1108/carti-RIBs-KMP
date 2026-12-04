### ADR-0025 iOS·macOS 셸의 Swift 타입은 이 레포의 생성기(`ribs-swift-gen`)가 스키마 JSON에서 만든다
- 상태: 채택
- 날짜: 2026-12-04
- 배경:
  - ADR-0021(제안)은 iOS·macOS 경계를 채널로 바꾸고, 화면 상태·액션은 스키마에서 생성한 Swift 타입으로 쓰자고 했다. 생성기는 carti-RIBs-Swift `bridge-gen`에 `--swift-out`이 생기기를 기다린다고 적었다.
  - carti-RIBs-Swift에는 이 기능을 쓸 곳이 없다. Swift 코어의 iOS 셸은 채널 없이 Swift 타입을 바로 쓴다. 그래서 이 레포만을 위한 기능을 다른 레포에 넣고 그 일정을 기다려야 했다.
  - ADR-0024로 wire 명세와 스키마 형식의 기준이 이 레포(`docs/wire-format.md`, `docs/schema-json.md`)가 됐다.
- 결정:
  1. JVM 모듈 `ribs-swift-gen`이 스키마 JSON version 3을 읽어 Swift 소스 하나를 만든다. 앱에는 들어가지 않는 빌드 도구다.
  2. Swift 런타임은 `swift/RIBsKMPChannel` 패키지다. `WireValue`(JSON 값), `Wire`(값 규칙), `WireCodable`, `WireDecodingError`를 둔다. Kotlin 프레임워크에 의존하지 않는다.
  3. 생성 규칙:
     - 피처마다 상태 `struct`와 액션 `indirect enum`을 만든다. 액션은 늘 `{"kind": …}` 객체다.
     - `types`의 struct는 `struct`다. enum은 rawType에 따라 `Int`·`String` raw 값 enum이고, rawType이 없으면 둘로 나뉜다. 연관값이 있으면 판별 유니언(`indirect enum`), 연관값이 하나도 없으면 이름 문자열 enum이다. 셸 기능 오류 타입은 연관값이 없어도 판별 유니언이다.
     - 모든 타입은 `Hashable`, `Sendable`이다.
     - wire `int32`는 Swift `Int`다. 디코딩할 때 32비트 범위를 검사하고, 범위 밖 값을 인코딩하면 계약 위반으로 멈춘다. `Int32` 캐스팅을 셸 코드에서 없애려는 것이다(ADR-0021).
     - `timestamp-ms`·`url`·`uuid`·`bytes`·`decimal`은 `Date`·`URL`·`UUID`·`Data`·`Decimal`이다.
     - Swift 예약어 이름은 백틱으로 감싼다.
  4. 생성 결과가 맞는지는 두 단계로 확인한다.
     - JVM 테스트: 커밋한 생성 파일(`swift/RIBsKMPChannel/Tests/RIBsKMPChannelTests/Generated/Sample.swift`)이 지금 생성기 출력과 같은지 본다. Windows에서도 돈다.
     - Mac CI: 그 파일을 컴파일하고, `fixtures/wire`의 values·invalid를 Kotlin 코덱과 같게 읽고 쓰는지 본다(`swift test`).
  5. 모든 case에 필드가 없는 sealed를 값 자리에 쓰면 `WireSchema.build`가 거부한다. Kotlin 코덱은 이런 sealed를 `{"kind": …}` 객체로 보내지만, 스키마에서는 이름 문자열 enum과 구별되지 않는다. 값이면 `enum class`를 쓴다. 셸 기능 오류 타입으로는 허용한다. 오류 타입은 늘 객체이기 때문이다.
- 고려했던 대안:
  (1) carti-RIBs-Swift `bridge-gen`에 `--swift-out`을 넣기: 생성기 하나에 규칙 하나다. 대신 그 레포에는 쓰는 곳이 없는 기능이고, 이 레포 #11이 다른 레포 일정에 묶인다. ADR-0024와도 맞지 않는다. 기각.
  (2) Swift `Codable`(`JSONDecoder`)로 생성하기: 생성 코드가 짧다. 대신 `Int64`를 10진 문자열로, `[K: V]`를 `[{key, value}]`로, 판별 유니언을 `kind`로 보내려면 결국 타입마다 `init(from:)`·`encode(to:)`를 직접 써야 한다. `int32` 자리의 `1.5`를 거르는 규칙도 `JSONDecoder` 안에서는 지키기 어렵다. 기각.
  (3) Gradle 플러그인으로 만들어 앱 빌드에서 바로 생성하기: 앱 쪽 설정이 줄어든다. 대신 아직 쓰는 앱이 없고(#11 전), 플러그인 배포 형태를 먼저 정해야 한다. 지금은 `JavaExec` 태스크로 두고, 샘플을 채널로 옮길 때 다시 본다.
  (4) 생성 파일을 커밋하지 않고 CI에서 매번 만들기: 파일과 생성기가 어긋날 일이 없다. 대신 Windows에서 생성 결과를 리뷰할 수 없고, Mac CI가 Gradle을 한 번 더 돌린다. 커밋하고 JVM 테스트로 최신인지 확인한다.
- 결과:
  - #11은 다른 레포를 기다리지 않는다. 남은 Swift 쪽 일은 채널 스토어(화면 트리)와 셸 기능 처리 인터페이스 생성이다(#31의 다음 PR).
  - 같은 스키마 규칙을 Kotlin(`WireSchema`·`Wire`)과 Swift(생성 코드·`Wire`) 두 곳에서 구현한다. 어긋나면 `fixtures/wire`를 쓰는 양쪽 테스트에서 드러난다.
  - Swift 쪽 확인은 Mac CI에서만 된다.
- 관련: ADR-0020, ADR-0021, ADR-0023, ADR-0024, 이슈 #11·#31
