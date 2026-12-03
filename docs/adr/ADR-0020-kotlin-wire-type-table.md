### ADR-0020 Kotlin 계약 타입은 중립 이름 표를 따르고, `kind`는 타입 이름에서 만들며, 스키마는 `WireSchema`가 쓴다
- 상태: 채택
- 날짜: 2026-12-03
- 배경:
  - ADR-0019는 Kotlin 코어가 wire v1을 말하게 했지만 `Decimal`·`Date`·`UUID`·`URL`·`Data`의 Kotlin 타입을 잠정으로 두고, 스키마 출력을 이슈 #14로 넘겼다.
  - carti-RIBs-Swift ADR-0040(#55, 커밋 `b2f2239`)이 다음을 정했다.
    - 중립 타입 이름(`int32`, `timestamp-ms`, `bytes`…)과 스키마 JSON `version: 2`
    - Swift `Int`를 `int32`로 보내기
    - `kind`는 case 이름 그대로 두고, 이름을 따로 지정하는 수단은 두지 않기
    - 제네릭은 타입 인자 조합 하나만, 재귀 타입 지원
    - 셸 기능 결과 세 case와 `Void` 성공에서 `value` 빼기
  - 지금 Kotlin 코덱은 sealed `kind`로 `@SerialName`을 쓴다. 이름을 붙이지 않으면 클래스 전체 이름이 나간다. 문자열 raw 값 enum도 `@SerialName`으로 표시해서, 스키마에서 case 이름(`push`)과 raw 값(`push_notification`)을 나눌 수 없다.
- 결정:
  1. **타입 표**: 중립 이름 → Kotlin 계약 타입.

     | 중립 이름 | Kotlin | 비고 |
     |---|---|---|
     | `bool` | `Boolean` | |
     | `int8`·`int16`·`int32` | `Byte`·`Short`·`Int` | Swift `Int`도 `int32`다. 32비트를 넘으면 계약에서 `Long`을 쓴다 |
     | `uint8`·`uint16`·`uint32` | `UByte`·`UShort`·`UInt` | |
     | `int64`·`uint64` | `Long`·`ULong` | wire는 10진 문자열 |
     | `float32`·`float64` | `Float`·`Double` | |
     | `decimal` | `WireDecimal` | 형식만 검사하는 문자열 값 클래스 |
     | `string` | `String` | |
     | `timestamp-ms` | `@Serializable(with = WireEpochMillis::class) Long` | |
     | `url`·`uuid`·`bytes` | `@Serializable(with = WireUrl/WireUuid/WireBytes::class) String` | 형식은 검사하지 않는다(Swift 명세와 같다). `bytes`는 Base64 문자열 그대로다 |

     `List`·`Set`·`Map`·nullable·`data class`·`enum class`·sealed는 ADR-0019 규칙 그대로다. 표시 serializer를 붙이지 않은 `String`은 스키마에 `string`으로 나간다. wire는 같다.
  2. **`kind` 이름**: sealed 하위 타입의 `kind`는 serialName의 마지막 마디에서 첫 글자를 소문자로 바꾼 값이다. 예를 들어 `SampleViewAction.LoadPage`는 `loadPage`다. 이름을 따로 붙이는 수단은 두지 않는다. 두 하위 타입이 같은 `kind`가 되면 계약 위반(`IllegalArgumentException`)이다. 디코더는 `kind`만 받고 클래스 전체 이름은 모르는 `kind`로 본다.
  3. **문자열 raw 값 enum**: 항목에 `@WireRawString("push_notification")`을 붙인다. 하나라도 붙이면 스키마 `rawType`이 `string`이다. 붙이지 않은 항목의 raw 값은 항목 이름이다. `@WireRawInt`와 함께 쓰면 스키마 생성에서 실패한다.
  4. **제네릭·재귀**: kotlinx 제네릭 serializer를 그대로 쓴다. 스키마에서 이름 하나는 타입 하나다. 같은 제네릭을 다른 인자로 또 쓰거나, 이름이 같은 다른 타입이 있으면 실패한다. 디스크립터가 같은지로 판단한다. 재귀 타입은 이름을 먼저 등록해 `{"named": …}`로 끝낸다.
  5. **셸 기능 결과**: `ShellResult.Success(JsonNull)`은 `{"kind": "success"}`로 `value`를 뺀다. 빠진 선택 값은 `null`로 읽히므로, `Optional` 반환의 `null`과 wire가 같다.
  6. **사용자 타입 매핑**(Swift `--type-map`): 사용자가 쓴 `KSerializer`의 디스크립터가 `PrimitiveSerialDescriptor(이름, STRING)`처럼 기본형이면 코덱은 그 kind의 wire 규칙을 쓴다. 스키마에는 그 kind의 중립 이름이 나간다.
  7. **스키마 출력**: `WireSchema.build(features)`가 `SerialDescriptor`에서 Swift `--schema-out`과 같은 형식의 JSON을 만든다. 차이는 셋이다.
     - Kotlin 계약에 없는 Swift 전용 필드(`interfaceModule`, 액션 인자 `label`)는 쓰지 않는다.
     - sealed case와 액션은 `kind` 이름순으로 쓴다. kotlinx가 하위 타입을 이름순으로 주어 선언 순서를 알 수 없다.
     - `types`는 처음 쓰인 순서다. Swift는 선언 순서다.
     
     같은지 확인할 때는 이 셋을 빼고 비교한다(`WireSchemaTest`).
- 고려했던 대안:
  (1) `timestamp-ms`에 `kotlin.time.Instant`: 표준 타입이다. 대신 kotlinx 기본 serializer가 ISO 문자열을 써서, 표시를 빠뜨리면 조용히 다른 wire가 나간다. carti-RIBs-Swift 생성 Kotlin과 명세 표도 `Long`이다. 기각. 필요해지면 `Instant`용 표시 serializer를 더한다.
  (2) `uuid`·`url`에 `kotlin.uuid.Uuid`·플랫폼 URL 타입: 형식을 타입이 보장한다. 대신 commonMain에 URL 타입이 없고, Swift 쪽 Kotlin 생성물(`String`)과 갈린다. 형식 검사를 넣으면 Swift 명세("Kotlin은 형식을 검사하지 않는다")와 디코딩 실패 기준이 달라진다. 기각.
  (3) `bytes`에 `ByteArray`: 실제 바이트를 다룬다. 대신 `data class` 동등성이 참조 비교가 되어 계약 타입 비교와 테스트가 깨진다. 기각. 앱이 필요할 때 `kotlin.io.encoding.Base64`로 바꾼다.
  (4) `decimal`에 JVM `BigDecimal`이나 외부 10진수 라이브러리: 산술이 된다. 대신 commonMain에 쓸 수 없거나 의존성이 는다. 기각.
  (5) `kind`를 ADR-0019처럼 `@SerialName`으로 정하기: kotlinx 관례다. 대신 Swift ADR-0040이 막은 이름 바꾸기가 되고, 빠뜨리면 클래스 전체 이름이 나간다. 기각.
  (6) 스키마에서 `label`을 프로퍼티 이름으로 채우기: 필드 수가 Swift와 같아진다. 대신 Swift의 이름 없는 연관값(`label: null`, 이름 `value`)과 이름이 `value`인 연관값을 Kotlin에서 구별할 수 없어 틀린 값을 쓰게 된다. 기각.
  (7) 스키마 출력을 Gradle 플러그인으로: 빌드에서 바로 파일을 쓴다. 대신 계약 클래스를 빌드 스크립트가 불러야 해 설정이 크다. 앱이 테스트나 작은 JVM 태스크에서 `WireSchema.build`를 부르면 된다. 보류.
- 결과:
  - `ribs-channel` 공개 API가 는다: `WireSchema`, `WireRawString`, `WireUrl`, `WireUuid`, `WireBytes`.
  - sealed 하위 타입에 붙은 `@SerialName`은 마지막 마디만 쓰인다. 이름을 바꾸는 용도로 쓰면 Swift와 어긋난다.
  - 같은 계약의 스키마가 Swift와 같은지는 `fixtures/wire/schema/Sample.json`(Swift 스냅숏 복사본)으로 확인한다.
  - 계약 위반은 처음 인코딩·디코딩할 때 `IllegalArgumentException`으로 드러난다. 디코딩 중이면 경로만 담은 `WireDecodingException`이 된다. 해당하는 경우는 다음과 같다.
    - 두 하위 타입의 `kind`가 같거나 빈 문자열이다.
    - enum 항목의 wire 값이 겹치거나, `@WireRawInt`를 일부 항목에만 붙이거나, `@WireRawInt`와 `@WireRawString`을 섞었다.
  - 약어로 시작하는 타입 이름은 첫 글자만 소문자가 된다(`URLChanged` → `uRLChanged`). Swift case `urlChanged`와 맞추려면 `UrlChanged`로 쓴다.
  - 제네릭 sealed 타입(`Result<T>`)은 디스크립터 비교로 인자 조합 충돌을 잡지 못할 수 있다. 확인하지 않았다. 계약에서는 제네릭을 `data class`에만 쓴다.
  - 사용자 타입 매핑의 스키마 표현은 carti-RIBs-Swift `--type-map`과 비교하지 않았다. carti-RIBs-Swift #51(`--schema-in`)에서 맞춘다.
- 관련: ADR-0019, 이슈 #8·#14, carti-RIBs-Swift ADR-0038·ADR-0040·#51·#55
