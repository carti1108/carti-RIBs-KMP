# 채널 wire format v1

셸(코어와 다른 언어로 쓴 부분: iOS Swift, TS 등)과 Kotlin 코어가 주고받는 메시지 형식이다. 이 레포의 기준 문서이고, 구현은 `ribs-channel`(`ChannelMessage`, `Wire`, `WireChannel`, `WireSchema`)이다. 결정의 이유는 [ADR-0019](adr/ADR-0019-ribs-channel-wire-codec.md)(코덱), [ADR-0020](adr/ADR-0020-kotlin-wire-type-table.md)(타입 표·`kind`·스키마), [ADR-0022](adr/ADR-0022-schema-version-3-and-per-repo-spec.md)(번호 호환), [ADR-0023](adr/ADR-0023-shell-calls-over-channel.md)(셸 기능 호출), [ADR-0024](adr/ADR-0024-own-wire-spec-and-fixtures.md)(명세·픽스처 소유)에 있다. Kotlin 계약을 쓰는 법은 [wire-contract.md](wire-contract.md), 스키마 JSON 형식은 [schema-json.md](schema-json.md)다.

다른 코어 구현(carti-RIBs-Swift)과는 wire `v`와 스키마 `version`이 같을 때만 서로 읽을 수 있다고 약속한다([버전 규칙](#버전-규칙)). 상대 레포의 문서는 이 레포의 기준이 아니다.

## 채널

- 앱당 채널 하나. 셸은 두 함수만 잇는다.
  - 코어 → 셸: `WireChannel(send = …)`에 넘긴 `send(message: String)`
  - 셸 → 코어: `WireChannel.receive(message: String)`
- 메시지 하나는 UTF-8 JSON 객체 하나다.
- 한 방향의 메시지는 보낸 순서대로 도착해야 한다. 두 방향 사이의 순서는 보장하지 않는다.
- 코어는 메시지를 한 스레드(메인)에서 처리한다(ADR-0005). 셸은 `receive`를 UI 스레드에서 부른다.
- 셸은 `send` 처리 중에 `receive`를 불러도 된다(재진입). 코어는 그 액션의 형식과 값만 바로 검사하고(틀리면 그 자리에서 `WireDecodingException`), 처리는 진행 중인 작업이 끝난 뒤 들어온 순서대로 한다. 그 사이 화면이 내려가면 버린다.

## envelope

모든 메시지는 `v`와 `op`를 가진다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `v` | 숫자 | 형식 버전. 지금은 `1` |
| `op` | 문자열 | 아래 여섯 가지 중 하나 |

### 코어 → 셸

| `op` | 필드 | 뜻 |
|---|---|---|
| `mount` | `screenId`, `feature`, `parentId`?, `slot`? | 화면 하나가 올라갔다. `feature`는 계약 이름(`WireSchema.Feature.name`). 자식 화면이면 부모 id와 슬롯 이름이 붙는다 |
| `render` | `screenId`, `state` | 그 화면의 상태 전체 스냅숏 |
| `unmount` | `screenId` | 화면이 내려갔다. 이후 그 id의 `action`은 버린다 |
| `request` | `requestId`, `port`, `method`, `args` | 셸 기능 호출. `port`는 셸 기능 이름, `method`는 함수 이름, `args`는 인자 이름을 키로 한 객체다. 필드 이름 `port`는 v1 그대로 둔다 |

### 셸 → 코어

| `op` | 필드 | 뜻 |
|---|---|---|
| `action` | `screenId`, `action` | 사용자의 액션 |
| `response` | `requestId`, `result` | `request`의 결과 |

`screenId`·`requestId`는 코어가 정하는 문자열이다(지금은 `"1"`, `"2"`…와 `"r1"`, `"r2"`…). 셸은 형식을 해석하지 않는다.

`result`는 세 case를 가진 판별 유니언이다.

```json
{"kind": "success", "value": …}
{"kind": "failure", "error": {"kind": …}}
{"kind": "transport", "message": "설명"}
```

- `value`는 반환 타입의 wire다. 반환값이 없으면 `{"kind": "success"}`로 `value`를 뺀다. 받는 쪽은 그때 `value`가 있어도 무시한다.
- `error`는 함수가 선언한 오류 타입(sealed)의 wire다. 연관값이 없어도 늘 `{"kind": …}` 객체다.
- 플랫폼이 만드는 오류(연결 실패, 입출력 실패, 타임아웃, 셸 예외)는 모두 `transport`다. `message`만 담고 공통 오류 코드는 두지 않는다.
- 모르는 결과 `kind`, 디코딩할 수 없는 `value`·`error`는 코어가 `transport` 오류(`ShellTransportException`)로 바꿔 호출자에게 돌려준다.

### 예

```json
{"v":1,"op":"mount","screenId":"1","feature":"LoggedOut"}
{"v":1,"op":"render","screenId":"1","state":{"errorMessage":null,"isLoading":false}}
{"v":1,"op":"action","screenId":"1","action":{"kind":"loginTapped","rawName":"kim"}}
{"v":1,"op":"unmount","screenId":"1"}
```

## 셸 기능 호출

코어가 셸의 기능을 `request`로 부르고 셸이 `response`로 답한다(ADR-0023). 셸 기능은 스키마 JSON의 `shellCapabilities`에 적힌다.

- 코어는 요청마다 새 `requestId`를 쓴다. 셸은 받은 `requestId`를 그대로 돌려준다.
- 셸은 `request` 하나에 `response`를 하나만 보낸다. 처리할 셸 기능·함수가 없거나 처리 중 예외가 나면 `transport`로 답한다.
- 코어는 호출이 취소되면 그 자리에서 끝내고, 나중에 온 그 id의 `response`와 모르는 id의 `response`를 버린다. 셸에 취소를 알리는 메시지는 없다.
- 코어는 시간 제한을 두지 않는다. 기다릴 시간은 호출하는 쪽이 정한다(ADR-0017). 셸이 플랫폼의 시간 제한을 넘기면 `transport`로 답한다.
- `request`는 화면 트리를 바꾸지 않는다.

```json
{"v":1,"op":"request","requestId":"r1","port":"SecureStorage","method":"read","args":{"key":"session"}}
{"v":1,"op":"response","requestId":"r1","result":{"kind":"success","value":"kim"}}
{"v":1,"op":"response","requestId":"r2","result":{"kind":"failure","error":{"kind":"denied"}}}
```

## 화면 수명

- 코어는 화면이 활성이고 배치됐을 때 `mount`, 둘 중 하나가 풀리면 `unmount`를 보낸다. 셸은 첫 `render`를 받기 전까지 그 화면을 그리지 않는다.
- 같은 `screenId`가 `unmount` 뒤에 다시 `mount`될 수 있다. 셸은 새 화면처럼 다룬다. 코어는 다시 올린 화면의 마지막 상태를 `mount` 바로 뒤에 `render`로 보낸다.
- `mount` 전이나 `unmount` 뒤에 온 그 id의 `action`은 코어가 버린다.
- 코어는 `action` 하나를 처리하는 동안 생긴 `render`를 화면마다 마지막 상태 하나로 합쳐, 그 처리가 끝날 때 처음 render한 화면 순서대로 보낸다. 그사이 `mount`·`unmount`는 바로 보내므로 합친 `render`는 그 화면의 `mount` 뒤에 온다. 처리 중 내려간 화면의 대기 `render`는 보내지 않는다. 액션 처리 밖(코루틴 등)에서 생긴 `render`는 바로 보낸다.
- 액션 처리가 예외로 끝나도 그때까지 모인 `render`는 보낸다.

### 화면 트리

화면은 id 트리를 이룬다. `parentId`가 없는 화면은 맨 위 화면이고, 있으면 부모의 `slot` 자리에 놓인다.

- 슬롯 이름은 부모 계약이 선언한다(`WireSchema.Feature.slots`, 스키마 `features[].slots`). 선언하지 않은 슬롯으로 온 `mount`는 셸이 오류로 본다. 코어는 검사하지 않는다.
- 자식의 `mount`는 언제나 부모의 `mount` 뒤에 온다. 부모가 아직 올라가지 않았으면 코어가 기다렸다가, 부모를 올린 뒤 기다리던 자식을 만든 순서대로 올린다.
- 부모가 내려가면 코어는 자식부터 깊은 순서로 `unmount`를 보낸다. 셸은 부모의 `unmount`만 받아도 그 아래 화면을 모두 지운다.
- 화면이 다른 부모나 슬롯으로 옮기면 `unmount` 뒤 새 자리로 `mount`가 온다.
- 슬롯 하나에는 화면 하나가 놓인다. 형제 슬롯을 어떻게 보일지(상세가 목록을 가리는지 등)는 셸의 부모 뷰가 정한다.

## 값

`state`·`action`·`args`·`result` 안의 값은 중립 wire 타입을 따른다. 원칙은 타입 하나에 정보를 잃지 않는 wire 형태 하나다. 중립 이름은 스키마 JSON이 쓰는 이름이다.

| 중립 이름 | wire | Kotlin 계약 |
|---|---|---|
| `bool` | `true`/`false` | `Boolean` |
| `int8`·`int16`·`int32` | 정수 숫자 | `Byte`·`Short`·`Int` |
| `uint8`·`uint16`·`uint32` | 정수 숫자 | `UByte`·`UShort`·`UInt` |
| `int64`·`uint64` | 10진 문자열 | `Long`·`ULong` |
| `float32`·`float64` | 숫자 | `Float`·`Double` |
| `decimal` | 문자열(`-?[0-9]+(\.[0-9]+)?`) | `WireDecimal` |
| `string` | 문자열 | `String` |
| `url`, `uuid` | 문자열 | `String`(`@Serializable(with = WireUrl/WireUuid::class)`) |
| `timestamp-ms` | epoch 밀리초 정수 | `Long`(`WireEpochMillis`) |
| `bytes` | Base64 문자열 | `String`(`WireBytes`) |
| optional | 값 또는 `null`. 필드는 없어도 `null`로 본다 | nullable |
| array, set | 배열. set은 원소가 순서를 가지면 정렬 | `List`, `Set` |
| dictionary(문자열 키) | 객체 | `Map<String, V>` |
| dictionary(문자열 raw 값 enum 키) | 객체(키는 raw 값) | `Map<E, V>` |
| dictionary(그 밖의 키) | `[{"key": k, "value": v}]`. 키가 순서를 가지면 정렬 | `Map<K, V>` |
| struct | 프로퍼티 이름을 키로 한 객체 | `data class` |
| raw 값 enum | raw 값 | `enum class`(`@WireRawString`·`@WireRawInt`) |
| 연관값 없는 enum | case 이름 문자열 | `enum class` |
| 판별 유니언 | `{"kind": "case 이름", 필드: 값, …}` | sealed(`data class`·`data object`) |
| 제네릭 | 인자를 채운 struct·enum과 같다 | `Page<Tag>` |
| 사용자 타입 | 정한 기본형 | 기본형 kind의 `KSerializer` |

- 화면 액션은 연관값이 없어도 늘 `{"kind": …}` 객체다.
- `kind`는 하위 타입 이름의 첫 글자를 소문자로 바꾼 값이다. 따로 지정하는 수단은 없다. 같은 sealed 안에서 `kind`가 겹치거나 비면 오류다. 필드 이름이 `kind`면 오류다.
- 제네릭은 계약 안에서 타입 인자 조합 하나로만 쓴다. 다른 인자로 또 쓰면 스키마를 만들 때 오류다.
- 자기 자신을 `List`·nullable·`Map` 값·sealed case로 가리키는 재귀 타입은 다른 타입과 같은 규칙으로 보낸다.
- `Float`·`Double`의 NaN·무한대는 JSON에 쓸 수 없다. 인코딩하면 계약 위반(`IllegalArgumentException`)이다.

### 디코딩 오류

받은 값이 계약 타입에 정보를 잃지 않고 들어가지 않으면 `WireDecodingException`이다.

- 정수 자리에 소수(`1.5`)나 범위 밖 값, 숫자로 온 `int64`, 범위 밖 10진 문자열
- 문법에 맞지 않는 `decimal`(`12abc`)
- 모르는 enum 값·`kind`, 빠진 필드, 같은 키가 두 번 든 `[{key, value}]`

`url`·`uuid`·`bytes`는 `String`으로 두므로 그 형식은 검사하지 않는다.

## 버전 규칙

번호는 둘이다. 메시지 형식은 envelope의 `v`(지금 `1`, `ChannelMessage.VERSION`), 스키마 JSON 형식은 `version`(지금 `3`, `WireSchema.VERSION`)이다. 다른 구현과는 번호가 같을 때만 서로 읽을 수 있다고 약속한다.

- 받는 쪽은 `v`가 자기가 아는 버전이 아니면 그 메시지를 오류로 처리한다.
- 같은 번호 안에서는 선택 필드를 더할 수만 있다. 받는 쪽은 모르는 필드를 무시한다.
- 선택 필드(`parentId`, `slot`)는 값이 없으면 빼서 보낸다. 받는 쪽은 `null`도 없는 것으로 본다.
- 필드를 지우거나 이름·타입·뜻을 바꾸거나 필수 필드를 더하면 번호를 올린다. `op`를 더하거나 지울 때도 `v`를 올린다. 모르는 `op`는 오류다.
- 이 레포가 먼저 바꾸면 번호를 올리고, 아래 변경 기록에 적고, 상대 레포에 이슈를 연다. 상대가 먼저 바꿨으면 이 레포가 따라올 때까지 그 번호에서는 호환되지 않는다.

### 변경 기록

| 번호 | 바뀐 점 |
|---|---|
| wire `v` 1 | 처음 형식(ADR-0019) |
| 스키마 `version` 2 | 타입 이름을 중립 이름으로(ADR-0020) |
| 스키마 `version` 3 | `features[].hasChildSlots`(bool) 대신 `features[].slots`(슬롯 이름 배열)(ADR-0022). 선택 필드 `shellCapabilities`(ADR-0023) |
