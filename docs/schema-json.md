# 스키마 JSON version 3

화면 계약(상태·액션과 그 안의 이름 있는 타입)과 셸 기능을 언어와 상관없이 적는 형식이다. [wire 명세](wire-format.md)의 일부다. `WireSchema.build(features, shellCapabilities)`가 이 형식을 쓴다. 셸 코드 생성기는 이 형식을 입력으로 읽는다.

번호를 바꾸는 규칙은 [버전 규칙](wire-format.md#버전-규칙)과 같다.

## 맨 위

```json
{
  "version": 3,
  "features": [ /* 피처 */ ],
  "types": [ /* 이름 있는 타입 */ ],
  "shellCapabilities": [ /* 셸 기능. 없으면 필드를 뺀다 */ ]
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| `version` | 정수 | `3` |
| `features` | 배열 | 피처. `WireSchema.build`에 넘긴 순서다 |
| `types` | 배열 | 피처와 셸 기능이 쓰는 이름 있는 struct·enum. 처음 쓰인 순서다 |
| `shellCapabilities` | 배열 | 선택. 코어가 `request`로 부르는 셸 기능. 없으면 셸 기능이 없다 |

## 피처

```json
{
  "name": "Sample",
  "stateType": "SampleViewState",
  "actionType": "SampleViewAction",
  "slots": ["main", "aside"],
  "stateFields": [{ "name": "title", "type": { "primitive": "string" } }],
  "actions": [{ "name": "close", "params": [] }]
}
```

| 필드 | 설명 |
|---|---|
| `name` | 계약 이름(`WireSchema.Feature.name`). wire `mount.feature`에 쓰인다 |
| `stateType`, `actionType` | 상태(`data class`)·액션(sealed) 타입 이름. 셸 생성물의 타입 이름이 된다. `types`에는 넣지 않지만 이름은 차지한다 |
| `slots` | 자식 화면을 둘 슬롯 이름. 자식이 없으면 `[]` |
| `stateFields` | 상태의 필드 |
| `actions` | 액션의 case. wire에서는 연관값이 없어도 늘 `{"kind": …}` 객체다 |

## 셸 기능

```json
{
  "name": "SecureStorage",
  "methods": [
    { "name": "read", "params": [{ "name": "key", "type": { "primitive": "string" } }],
      "returnType": { "optional": { "primitive": "string" } }, "errorType": "StorageError" }
  ]
}
```

| 필드 | 설명 |
|---|---|
| `name` | 셸 기능 이름(`ShellCapability.name`). wire `request.port`에 쓰인다 |
| `methods[].name` | 함수 이름. wire `request.method`에 쓰인다 |
| `methods[].params` | 인자. `ShellMethod.args` 클래스의 필드이고 `name`이 `request.args`의 키다 |
| `methods[].returnType` | 반환 타입. 반환값이 없으면(`Unit`) `null`이고 `success`에 `value`가 없다 |
| `methods[].errorType` | 오류 타입 이름. `types`의 enum(sealed)이다. `failure.error`에서는 늘 `{"kind": …}` 객체다 |

## 이름 있는 타입

```json
{ "name": "Tag", "kind": "struct", "fields": [{ "name": "label", "type": { "primitive": "string" } }] }
{ "name": "Priority", "kind": "enum", "rawType": "int32", "cases": [{ "name": "low", "rawValue": "1", "params": [] }] }
```

| 필드 | 설명 |
|---|---|
| `name` | 타입 이름(serialName의 마지막 마디). 계약 안에서 하나다. 제네릭은 인자를 채운 하나로만 나온다 |
| `kind` | `struct`(`data class`) 또는 `enum`(`enum class`, sealed) |
| `fields` | struct의 필드 |
| `rawType` | enum만. `string`(`@WireRawString`), `int32`(`@WireRawInt`), `null`(raw 값 없음, sealed 포함) |
| `cases` | enum의 case. sealed는 `kind` 이름순이다 |

## 필드와 case

- 필드: `{ "name": 이름, "type": 타입 }`. 이름이 wire 객체의 키다.
- case: `{ "name": case 이름, "rawValue": raw 값?, "params": [인자] }`.
  - `rawValue`는 raw 값 enum에만 있고 늘 문자열이다(`int32`면 `"1"`).
  - 인자: `{ "name": wire 키, "type": 타입 }`.
  - `name`이 `kind`인 인자는 쓸 수 없다. wire의 판별 필드다.

다른 구현이 쓴 스키마에는 인자 `label`, 피처 `interfaceModule` 같은 그 구현 전용 필드가 있을 수 있다. 읽는 쪽은 모르는 필드를 무시한다.

## 타입 표기

키 하나짜리 객체다.

| 표기 | 뜻 |
|---|---|
| `{ "primitive": 중립 이름 }` | [값 표](wire-format.md#값)의 중립 이름(`bool`, `int8`…`uint64`, `float32`, `float64`, `decimal`, `string`, `url`, `uuid`, `timestamp-ms`, `bytes`) |
| `{ "optional": T }` | 값 또는 `null` |
| `{ "array": T }`, `{ "set": T }` | 배열 |
| `{ "dictionary": { "key": K, "value": V } }` | 키가 `string`·문자열 raw 값 enum이면 객체, 그 밖이면 `[{key, value}]` |
| `{ "named": 이름 }` | `types`에 있는 타입 |

## 순서

배열 순서는 생성물의 선언 순서가 된다. 이 레포는 sealed case를 `kind` 이름순으로, `types`를 처음 쓰인 순서로 쓴다. 순서가 달라도 wire는 같다.
