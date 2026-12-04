# iOS 로그인 샘플, 채널 경로

`samples/ios-login`과 같은 앱을 Obj-C 헤더 대신 wire 채널로 붙인 샘플입니다(ADR-0021). 두 앱을 나란히 두고 경계 코드, 빌드 시간, render 비용을 비교합니다.

| 위치 | 역할 |
|---|---|
| `samples/login-channel` | Kotlin 코어. login-shared RIB 트리를 `ChannelView`로 그리고 `LoginChannelApp`만 내보낸다(`LoginChannel.xcframework`) |
| `swift/RIBsKMPChannel` | 채널 런타임: `ChannelStore`(화면 트리), `WireValue`·`Wire`(값 규칙) |
| `Sources/Generated/LoginChannel.swift` | `ribs-swift-gen`이 화면 계약 스키마에서 만든 상태·액션 타입. 고치지 않는다 |
| `Sources/ChannelScreens.swift` | 스토어의 상태를 순수 뷰에 넘기고 입력을 액션으로 보내는 어댑터 |
| `../ios-login/Sources/{LoggedOutView,LoggedInView,TodoViews}.swift` | 두 앱이 같이 쓰는 순수 뷰(ADR-0011) |

## 실행

Mac에서만 가능합니다.

```bash
./gradlew :samples:login-channel:assembleLoginChannelDebugXCFramework
cd samples/ios-login-channel && tuist generate
```

화면 계약(`samples/login-channel`의 `LoginChannelContract`)을 바꾸면 생성 Swift를 다시 만듭니다. `:samples:login-channel:jvmTest`가 최신인지 확인합니다.

```bash
./gradlew :samples:login-channel:generateLoginSwift
```

## Obj-C 헤더 경로와 다른 점

- Swift 화면 코드는 `KotlinArray`, `Int32` 캐스팅, `@ObjCName`에 기대지 않는다. 상태는 `Int`·`[TodoItem]`·망라되는 enum 같은 생성 Swift 타입이다.
- Kotlin 프레임워크의 공개 표면은 `LoginChannelApp`(`init(authDelayMillis:onMessage:)`, `send(message:)`, `start()`, `stop()`) 하나다. render 실측용으로 목록 크기를 정하는 `init(authDelayMillis:todoCount:onMessage:)`가 더 있다.
- 상세 화면은 LoggedIn의 `detail` 슬롯에 오고, 열려 있으면 목록 대신 보인다.
- 상태 복원(ADR-0008)과 시스템 뒤로 가기 연결은 아직 없다. 코어는 Root의 `backPressed` 액션을 받는다.

## render 실측

Debug 빌드를 실행 인자 `-renderBenchmarkTodos 100`으로 띄우면 할 일 100개로 시작하고, 상세 화면의 "완료로 표시" 왕복 시간을 `os.Logger`(서브시스템 `RenderBenchmark`)로 남깁니다(`Sources/RenderBenchmark.swift`). 방법과 결과는 `docs/building.md` "채널 경로(ADR-0021) 실측"에 있습니다.
