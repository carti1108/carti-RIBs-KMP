### ADR-0019 wire v1 채널은 `ribs-channel` 모듈에 두고, 값 코덱은 SerialDescriptor를 읽는 전용 Encoder/Decoder로 만든다
- 상태: 채택 (`kind` 이름·문자열 raw 값 enum·잠정 타입은 ADR-0020이 대체)
- 날짜: 2026-12-02
- 배경:
  - 이슈 #8·#9: Kotlin 코어가 carti-RIBs-Swift와 같은 wire v1(`docs/wire-format.md`, ADR-0037·0038, 커밋 `e36b1ee`)을 말해야 한다. 다른 언어 셸(채널)과는 JSON 메시지만 주고받는다. Android·웹 Kotlin 셸은 지금처럼 직접 호출한다.
  - wire 값 규칙은 kotlinx `Json` 기본 동작과 다르다. `Long`은 10진 문자열, raw 값 enum은 raw 값(정수 포함), 문자열이 아닌 키의 Map은 `[{"key", "value"}]`, 정보를 잃는 값은 디코딩 실패다. 기본 디코더는 `UShort` 자리의 `-1`을 65535로 받는다.
  - 공용 픽스처(`Fixtures/wire/`)의 `invalid`는 모두 디코딩에 실패해야 한다.
  - ADR-0012는 kotlinx.serialization을 샘플(`todo-data`)에만 두었다. 웹 산출물에 gzip 57KB가 붙는다.
- 결정:
  - 새 라이브러리 모듈 `ribs-channel`(commonMain, `explicitApi`, ABI 덤프)에 envelope, 채널, 화면 레지스트리, 값 코덱을 둔다. 스키마 출력은 이슈 #14로 넘긴다. Swift `--schema-out`이 Swift 타입 이름(`Int8`, `Date`, `URL`)을 써서, Kotlin 타입만으로는 같은 스키마를 만들 수 없기 때문이다(중립 이름은 carti-RIBs-Swift #55). kotlinx.serialization(core, json)은 이 모듈만 의존한다. `ribs-core`는 바뀌지 않는다.
  - 값 코덱은 kotlinx.serialization의 `Encoder`/`Decoder`를 직접 구현한 wire 형식이다. 계약은 평범한 `@Serializable` 타입으로 쓰고, 코덱이 `SerialDescriptor`의 종류에 따라 규칙을 적용한다. JSON 트리는 `JsonElement`로 다룬다.
    - `Int`·`Short`·`Byte`·`UInt`·`UShort`·`UByte`: 정수 숫자. 소수·범위 밖은 실패.
    - `Long`·`ULong`: 10진 문자열. 숫자로 오거나 범위 밖이면 실패.
    - `Float`·`Double`: 숫자. NaN·무한대는 인코딩할 때 계약 위반으로 실패.
    - 값 없는 `enum class`: 이름 문자열(`@SerialName`이 raw 값). 정수 raw 값 enum은 항목마다 `@WireRawInt(값)`을 붙이고 그 값을 숫자로 보낸다(`@SerialInfo`라 descriptor에서 읽는다).
    - `sealed` 계층: `{"kind": "<SerialName>", 필드…}` 평탄 객체. `object`는 `{"kind": …}`.
    - `Map<String, V>`와 문자열 enum 키 Map: 객체. 그 밖의 키: `[{"key", "value"}]`. 같은 키가 두 번이면 실패.
    - 빠진 필드는 nullable이면 기본값이 있어도 `null`(Swift `decodeIfPresent`), 아니면 실패. 모르는 필드는 무시.
    - 숫자는 JSON 문법만 받는다(앞자리 0, 지수 표기 정수, `1.5f` 거부). `Float` 범위 밖은 실패.
    - `Set`과 정렬 가능한 키는 인코딩할 때 정렬한다. sealed case에 `kind` 프로퍼티가 있으면 인코딩할 때 계약 위반이다.
    - 디코딩 오류 메시지는 JSON 경로와 이유만 담고, 받은 값(모르는 kind, 맵 키, 파서가 본 텍스트)은 담지 않는다.
  - 플랫폼 공통 타입이 없는 값은 잠정적으로 다음과 같이 둔다. 최종 결정은 이슈 #14와 carti-RIBs-Swift #55가 한다.
    - `Decimal`: 값 클래스 `WireDecimal(text)`. `-?[0-9]+(\.[0-9]+)?`가 아니면 실패.
    - `Date`: `Long` epoch 밀리초(명세 표).
    - `UUID`·`URL`·`Data`: `String`(명세 표). 형식은 검사하지 않는다.
  - 픽스처는 이 레포 `fixtures/wire/`에 복사하고 출처 커밋을 그 폴더 README에 적는다. JS·Native 테스트는 파일을 읽을 수 없으므로 Gradle이 commonTest용 Kotlin 상수로 만든다.
- 고려했던 대안:
  (1) kotlinx `Json` + 필드별 커스텀 serializer: 코드가 적다. 대신 계약을 쓰는 사람이 `Long`마다 표시해야 하고, 빠뜨리면 조용히 다른 형식이 나간다. 부호 없는 정수의 음수를 막지 못한다. 기각.
  (2) 직접 만든 JSON 파서와 손으로 쓴 코덱(Swift `RIBsChannel` 방식): 의존성이 없다. 대신 Kotlin에는 생성기가 없어 계약마다 코덱을 손으로 써야 한다. 기각.
  (3) `ribs-core`에 채널을 넣기: 모듈이 하나 준다. 대신 채널을 쓰지 않는 Android·웹 앱도 직렬화 비용을 낸다. 기각.
  (4) git submodule이나 Gradle 다운로드로 픽스처 받기: 원본과 늘 같다. 대신 CI·Windows 설정이 늘고, 픽스처를 갱신할 때 차이가 이 레포 diff에 보이지 않는다. 기각.
- 결과:
  - 알려진 한계: 객체 형태 Map의 중복 키는 JSON 파서가 마지막 것만 남겨 막지 못한다. 사용자 값 클래스 원소·키는 정렬하지 않는다. 문자열 정렬은 UTF-16 순서라 Swift(유니코드 스칼라 순서)와 BMP 밖 문자에서 다를 수 있다.
  - 테스트는 CI `ci.yml`에서 JVM·JS(Node·ChromeHeadless), `ios.yml`에서 Kotlin/Native(`macosArm64Test`)로 돈다. iOS 타깃은 컴파일만 하지 않고 macOS 테스트로 대신한다. Windows 개발 PC에서는 Native를 확인할 수 없다.
  - 계약 타입은 kotlinx.serialization 플러그인을 쓰는 모듈에 둔다.
  - wire 형식을 바꾸려면 이 레포와 carti-RIBs-Swift의 픽스처를 함께 갱신한다.
  - 웹에서 채널을 쓰는 앱만 직렬화 비용(gzip 약 57KB, ADR-0012 실측)을 낸다.
- 관련: ADR-0008, ADR-0009, ADR-0012, ADR-0017, 이슈 #8·#9·#14, carti-RIBs-Swift ADR-0037·0038·#51·#55
