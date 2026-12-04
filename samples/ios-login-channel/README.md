# iOS 로그인 샘플 (SwiftUI, 채널)

공유 코드의 RIB 트리(Root → LoggedOut ⇄ LoggedIn → TodoList·TodoDetail)를 wire 채널과 생성 Swift 타입으로 그리는 iOS 앱입니다(ADR-0021, ADR-0027). 예전 Obj-C 헤더 경로 샘플(`samples/ios-login`)과 비교한 실측은 `docs/building.md`에 있습니다.

| 위치 | 역할 |
|---|---|
| `samples/login-channel` | Kotlin 코어. login-shared RIB 트리를 `ChannelView`로 그리고 `LoginChannelApp`만 내보낸다(`LoginChannel.xcframework`) |
| `swift/RIBsKMPChannel` | 채널 런타임: `ChannelStore`(화면 트리), `WireValue`·`Wire`(값 규칙) |
| `Sources/Generated/LoginChannel.swift` | `ribs-swift-gen`이 화면 계약 스키마에서 만든 상태·액션 타입. 고치지 않는다 |
| `Sources/ChannelScreens.swift` | 스토어의 상태를 순수 뷰에 넘기고 입력을 액션으로 보내는 어댑터 |
| `Sources/Views/` | 순수 뷰(ADR-0011). 값과 콜백만 받는다 |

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
- Kotlin 프레임워크의 공개 표면은 `LoginChannelApp`(`init(authDelayMillis:onMessage:)`, `send(message:)`, `start(savedState:)`, `saveState()`, `stop()`) 하나다. render 실측용으로 목록 크기를 정하는 `init(authDelayMillis:todoCount:onMessage:)`가 더 있다.
- 상세 화면은 LoggedIn의 `detail` 슬롯에 오고, 열려 있으면 목록 대신 보인다.
- 상태 복원(ADR-0008)은 `@SceneStorage`로 한다. 백그라운드로 갈 때 `saveState()`를 저장하고, 다음 실행에 `start(savedState:)`로 넘긴다.
- iOS에는 시스템 뒤로 가기가 없어 Root의 `backPressed` 액션을 보내지 않는다. 상세는 화면의 뒤로 버튼(`backTapped`)으로 닫는다.

## render 실측

Debug 빌드를 실행 인자 `-renderBenchmarkTodos 100`으로 띄우면 할 일 100개로 시작하고, 상세 화면의 "완료로 표시" 왕복 시간을 `os.Logger`(서브시스템 `RenderBenchmark`)로 남깁니다(`Sources/RenderBenchmark.swift`). 방법과 결과는 `docs/building.md` "채널 경로(ADR-0021) 실측"에 있습니다.

## 샘플 시나리오

세 플랫폼 샘플(iOS 채널, Android, 웹)이 같은 `login-shared` 트리를 씁니다.

| 시나리오 | 다루는 것 |
|---|---|
| 로그인(LoggedOut) | `PresentableInteractor` 입력 검증, 비동기 요청과 취소, 중복 요청 무시 |
| 할 일 목록 → 상세 | `list`·`detail` 슬롯, Builder 런타임 인자, 뒤로 가기(자식부터 처리) |
| 상세에서 완료 표시 | 공유 `TodoStore`(Component `shared`)를 통한 결과 전달, Flow 구독 |
| 세션 시간 표시 | `Worker`, 로그아웃 시 정지, 메인 디스패처 스코프에서 뷰 갱신 |
| 상태 저장·복원 | 로그인 사용자, 열린 상세, 완료 항목을 `RibState`로 저장(Android는 `SavedStateHandle`, iOS는 `@SceneStorage`) |
