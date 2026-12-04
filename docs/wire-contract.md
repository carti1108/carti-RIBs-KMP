# wire 계약 쓰기 (`ribs-channel`)

다른 언어 셸과 채널로 주고받는 화면 상태·액션을 Kotlin으로 쓰는 법이다. 형식 자체는 이 레포 [wire 명세](wire-format.md)와 [스키마 JSON](schema-json.md)이 기준이다. 이 레포의 결정은 [ADR-0019](adr/ADR-0019-ribs-channel-wire-codec.md)(코덱)와 [ADR-0020](adr/ADR-0020-kotlin-wire-type-table.md)(타입 표, `kind`, 스키마), [ADR-0022](adr/ADR-0022-schema-version-3-and-per-repo-spec.md)(스키마 version 3, 호환 규칙)에 있다.

## 타입 표

| 중립 이름 | Kotlin | wire |
|---|---|---|
| `bool` | `Boolean` | `true`/`false` |
| `int8`·`int16`·`int32` | `Byte`·`Short`·`Int` | 정수 숫자 |
| `uint8`·`uint16`·`uint32` | `UByte`·`UShort`·`UInt` | 정수 숫자 |
| `int64`·`uint64` | `Long`·`ULong` | 10진 문자열 |
| `float32`·`float64` | `Float`·`Double` | 숫자 |
| `decimal` | `WireDecimal` | 10진 문자열 |
| `string` | `String` | 문자열 |
| `timestamp-ms` | `@Serializable(with = WireEpochMillis::class) Long` | epoch 밀리초 정수 |
| `url` | `@Serializable(with = WireUrl::class) String` | 문자열 |
| `uuid` | `@Serializable(with = WireUuid::class) String` | 문자열 |
| `bytes` | `@Serializable(with = WireBytes::class) String` | Base64 문자열 |

- Swift `Int`는 `int32`다. 32비트를 넘을 수 있는 값은 양쪽 계약에서 `Long`(`Int64`)을 쓴다.
- `List`·`Set`은 배열, `Map<String, V>`와 문자열 enum 키 Map은 객체, 그 밖의 키는 `[{"key", "value"}]`다.
- `data class`는 객체, sealed는 `{"kind": …, 필드…}`, 값 없는 `enum class`는 이름 문자열이다.

## 이름 규칙

```kotlin
@Serializable
sealed interface TodoViewAction {
    @Serializable data object Refresh : TodoViewAction            // {"kind":"refresh"}
    @Serializable data class LoadPage(val value: Page<Todo>) : TodoViewAction  // {"kind":"loadPage","value":…}
}

@Serializable
enum class Channel {
    @WireRawString("email") email,
    @WireRawString("push_notification") push,   // wire "push_notification", 스키마 case 이름 push
}

@Serializable
enum class Priority { @WireRawInt(0) low, @WireRawInt(5) normal }  // wire 0, 5
```

- `kind`는 하위 타입 이름의 첫 글자를 소문자로 바꾼 값이다. `@SerialName`으로 바꾸지 않는다.
- sealed case에 `kind` 프로퍼티를 두지 않는다.
- 이름 없는 Swift 연관값은 Kotlin에서 `value`(하나), `arg0`…(여럿)으로 쓴다.
- 제네릭은 계약 안에서 타입 인자 조합 하나로만 쓴다(`Page<Todo>`만, `Page<Tag>`와 함께 쓰지 않는다).
- 제네릭은 `data class`에만 쓴다. 약어로 시작하는 이름은 `UrlChanged`처럼 쓴다(`kind`가 `urlChanged`).

## 스키마 만들기

```kotlin
val schema = WireSchema.build(
    listOf(
        WireSchema.Feature(
            "Todo",
            TodoViewState.serializer().descriptor,
            TodoViewAction.serializer().descriptor,
            slots = listOf("detail"), // 자식 화면 슬롯. wire mount.slot 값. 자식이 없으면 생략
        ),
    ),
)
```

Swift `bridge-gen --schema-out`과 같은 형식이고 `version`은 3이다. Swift 전용 필드(`interfaceModule`, `label`)는 없고, sealed case는 `kind` 이름순이다. Swift `bridge-gen --schema-in`이 이 출력을 그대로 읽는다.

## 버전

- 메시지 envelope는 `v`(지금 1, `ChannelMessage.VERSION`), 스키마 JSON은 `version`(지금 3, `WireSchema.VERSION`)이다.
- 다른 구현(carti-RIBs-Swift)과는 번호가 같을 때만 서로 읽는다. 같은 번호 안에서는 선택 필드만 더한다. 필드를 지우거나 뜻을 바꾸면 번호를 올리고 상대 레포에 이슈를 연다([ADR-0022](adr/ADR-0022-schema-version-3-and-per-repo-spec.md)).

## 채널 화면 (`WireChannel`)

```kotlin
val channel = WireChannel(send = shell::send)
val root = channel.screen("LoggedIn", LoggedInState.serializer(), LoggedInAction.serializer()) { interactor.handle(it) }
root.placeAtRoot()
root.setActive(true)              // 활성이고 배치됐으니 mount

val list = channel.screen("TodoList", TodoListState.serializer(), TodoListAction.serializer()) { /* … */ }
list.placeIn(root.screenId, "list") // 부모가 올라가 있으면 바로, 아니면 부모가 올라간 뒤 mount
list.setActive(true)
list.render(state)                // 올라가 있지 않으면 기억했다가 mount 바로 뒤에 보낸다
```

- 화면은 활성(`setActive`)이고 배치됐을(`placeAtRoot`, `placeIn`) 때만 `mount`한다. 자식은 언제나 부모 뒤에 올라간다.
- 화면이 내려가면(비활성, `removeFromParent`, `close`) 자식부터 깊은 순서로 `unmount`한다. 다시 올라가면 같은 id로 `mount`하고 마지막 상태를 다시 보낸다.
- 슬롯 이름은 부모 계약의 `slots`에 있는 이름을 쓴다. 코어는 검사하지 않고, 셸의 생성 스토어가 검사한다.
- 규칙은 [wire 명세](wire-format.md) "화면 수명"·"화면 트리"에 있다.

### 뷰 계약: 상태 하나 + sealed 액션 + 슬롯 (`StateView`, ADR-0027)

```kotlin
@Serializable data class LoggedInViewState(val userName: String, val sessionSeconds: Int)
@Serializable sealed interface LoggedInViewAction { @Serializable data object LogoutTapped : LoggedInViewAction }
enum class LoggedInSlot { list, detail }
typealias LoggedInViewContract = SlotView<LoggedInViewState, LoggedInViewAction, LoggedInSlot>

// 인터랙터
override fun didBecomeActive() { presenter.actions = ActionListener(::handle); presenter.render(initialState) }
override fun willResignActive() { presenter.actions = null }

// 채널 경로: 화면별 클래스 없이 범용 뷰로 구현한다
override fun makeLoggedInView(): LoggedInViewContract =
    SlotChannelView(channel, "LoggedIn", LoggedInViewState.serializer(), LoggedInViewAction.serializer())

// 스키마
WireSchema.Feature("LoggedIn", LoggedInViewState.serializer().descriptor, LoggedInViewAction.serializer().descriptor,
    slots = LoggedInSlot.entries.map { it.name })
```

- 계약 상태·액션 타입이 그대로 wire 타입이다. 인터랙터는 `didBecomeActive`에서 첫 상태를 `render`한다(셸은 첫 `render` 전에는 그리지 않는다).
- 라우터는 `viewController.show(child.viewControllable, LoggedInSlot.list)`로 자식을 둔다. 슬롯 enum 이름이 wire `mount.slot`이다.
- Android·웹 뷰도 같은 계약을 구현한다: `render`로 그리고 `actions?.onAction(…)`으로 보낸다.

### RIB 뷰를 채널로 그리기 (`ChannelView`)

아래는 ADR-0027 이전 계약(리스너 메서드)을 채널로 그리는 방법이다. 새 계약은 위 `StateChannelView`를 쓴다.

```kotlin
class LoggedOutChannelView(channel: WireChannel) :
    ChannelView<LoggedOutViewState, LoggedOutViewAction>(channel, "LoggedOut", LoggedOutViewState.serializer(), LoggedOutViewAction.serializer()),
    LoggedOutViewContract {
    override var listener: LoggedOutPresentableListener? = null
        set(value) { field = value; setActive(value != null) }      // 인터랙터 활성 구간 = 화면 활성

    override fun render(state: LoggedOutViewState) = renderState(state)

    override fun onAction(action: LoggedOutViewAction) = when (action) {
        is LoggedOutViewAction.LoginTapped -> listener?.didTapLogin(action.rawName)
    }
}

rootRouter.launch(ChannelViewHost)   // 맨 위 화면
```

- 부모 뷰의 `showXxx(child)`·`hideXxx(child)`는 `showChild(child, "slot")`·`hideChild(child)`를 부른다. 숨긴 뷰는 닫혀서 다시 쓸 수 없다.
- 리스너가 없는 뷰(루트 등)는 `init { setActive(true) }`. 규칙은 [ADR-0026](adr/ADR-0026-rib-views-over-channel.md).

## 셸 기능 부르기 (`WireChannel.call`)

```kotlin
@Serializable data class ReadArgs(val key: String)
@Serializable sealed interface StorageError { @Serializable data object Denied : StorageError }

val read = ShellMethod("read", ReadArgs.serializer(), String.serializer().nullable, StorageError.serializer())
val storage = ShellCapability("SecureStorage", listOf(read))

// 채널 어댑터: ADR-0017 인터페이스를 구현하고 wire 결과를 그 기능의 결과로 바꾼다.
class ChannelSecureStorage(private val channel: WireChannel) : SecureStorage {
    override suspend fun read(key: String): SecureReadResult = try {
        when (val result = channel.call(storage, read, ReadArgs(key))) {
            is ShellCallResult.Success -> result.value?.let(SecureReadResult::Found) ?: SecureReadResult.NotFound
            is ShellCallResult.Failure -> SecureReadResult.Denied
        }
    } catch (error: ShellTransportException) {
        throw SecureStorageException(error.message.orEmpty())
    }
    // …
}
```

- 오류 타입은 sealed다. 연관값이 없어도 wire는 `{"kind": …}` 객체다. 반환값이 없으면 `Unit.serializer()`를 쓴다.
- 셸이 결과를 만들지 못했거나 결과를 읽을 수 없으면 `ShellTransportException`, 취소는 `CancellationException`이다. 취소한 호출의 늦은 응답은 버린다.
- 스키마에 넣으려면 `WireSchema.build(features, shellCapabilities = listOf(storage))`. 규칙은 [wire 명세](wire-format.md) "셸 기능 호출"과 [ADR-0023](adr/ADR-0023-shell-calls-over-channel.md)에 있다.

## iOS·macOS 셸용 Swift 타입 만들기

```kotlin
// 앱 쪽 build.gradle.kts. 예시는 ribs-swift-gen의 generateSampleSwift 태스크다.
tasks.register<JavaExec>("generateShellSwift") {
    classpath = project(":ribs-swift-gen").extensions.getByType<SourceSetContainer>()["main"].runtimeClasspath
    mainClass.set("com.carti.ribs.swiftgen.MainKt")
    args("build/schema.json", "ios/Generated/Shell.swift")   // 입력 스키마, 출력 Swift
}
```

- 입력은 `WireSchema.build`가 쓴 스키마 JSON, 출력은 Swift 파일 하나다. 생성 코드는 `swift/RIBsKMPChannel` 패키지(`WireValue`, `Wire`)를 쓴다.
- 상태는 `struct`, 액션과 sealed는 `indirect enum`, raw 값 enum은 `Int`·`String` enum이다. `int32`는 Swift `Int`다. 규칙은 [ADR-0025](adr/ADR-0025-swift-shell-generator.md).
- 모든 case에 필드가 없는 sealed는 값 자리에 쓸 수 없다(`WireSchema.build`가 거부). `enum class`를 쓴다.

### 셸에서 화면 트리 그리기 (`ChannelStore`)

```swift
let store = ChannelStore(features: ChannelContract.features) { core.receive($0) }  // 셸 → 코어
core.onMessage = { try? store.receive($0) }                                        // 코어 → 셸 (메인 스레드)

// SwiftUI: store.roots, store.child(of:slot:)로 트리를 따라 그린다.
if let state = try store.state(of: id, as: SampleViewState.self) { SampleView(state: state) }
store.send(SampleViewAction.refresh, to: id)
```

- `mount`·`render`·`unmount`로 화면 id 트리와 화면별 마지막 상태를 든다(`@Observable`). 첫 `render` 전에는 상태가 `nil`이라 그리지 않는다.
- 부모의 `unmount`만 받아도 아래 화면을 모두 지운다. 모르는 계약, 선언하지 않은 슬롯, 차 있는 슬롯으로 온 `mount`는 `ChannelStoreError`다.
- `request`는 `store.shell`(`ChannelShell`)에 넘기고 `response`를 한 번만 보낸다. `shell`이 없으면 `transport`로 답한다.

### 셸 기능 구현하기 (`<이름>Shell`, `ChannelContractShell`)

스키마의 `shellCapabilities`마다 `@MainActor` 프로토콜 `<이름>Shell`이 생긴다. 인자 이름이 Swift 레이블이다.

```swift
final class KeychainStorage: SecureStorageShell {
    func read(key: String) async throws -> String? {
        guard allowed else { throw StorageError.denied }   // 선언한 오류 → failure
        return try keychain.read(key)                       // 그 밖의 오류 → transport
    }
}

let shell = ChannelContractShell()
shell.secureStorage = KeychainStorage()
store.shell = shell
```

- 선언한 오류 타입(셸 기능 `errorType`, 생성 enum은 `Error`를 따른다)을 던지면 `failure`, 그 밖의 오류는 `transport`(설명 문자열)로 보낸다.
- 구현을 넣지 않은 셸 기능, 모르는 함수, 읽을 수 없는 인자는 `transport`로 답한다. 응답은 요청 하나에 한 번만 간다.
- 코어가 호출을 취소해도 셸에는 알리지 않는다. 늦게 보낸 응답은 코어가 버린다.
