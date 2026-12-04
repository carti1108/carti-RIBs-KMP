# 아키텍처 규칙

이 프레임워크는 Uber RIBs-iOS를 Kotlin Multiplatform 공유 코드로 옮긴 것이다([ADR-0010](adr/ADR-0010-uber-ribs-ios-as-reference.md)). 이름과 생명주기 순서는 원본을 따르고, 공유 코드로 옮길 수 없는 부분만 바꾼다. 파일별 대응은 [upstream-comparison.md](upstream-comparison.md)에 있다.

## 레퍼런스와 범위

| 레퍼런스 | 따르는 범위 |
|---|---|
| uber/RIBs | RIB 트리, 생명주기, 라우팅, DI |
| Crux | 코어와 셸의 경계: 메시지, 생성 타입, 셸 기능, 코어 테스트 방식 |

두 레퍼런스가 부딪히는 곳은 자식 뷰 배치다. Router는 트리만 정하고, 화면을 어디에 놓을지는 셸이 정한다.

[carti-RIBs-Swift](https://github.com/carti1108/carti-RIBs-Swift)와는 같은 wire 프로토콜을 쓰는 두 코어 구현이다. 셸이 코어를 부르는 방식은 셸 언어에 따라 다르다.

- 코어와 같은 언어 셸(Android, 웹 JS): 컴파일러가 주는 타입 있는 호출을 그대로 쓴다([ADR-0009](adr/ADR-0009-web-bridge-via-kotlin-view-store.md)).
- 다른 언어 셸: 채널로 직렬화한 메시지를 주고받는다. iOS·macOS를 채널로 옮길지는 아직 정하지 않았고, 지금은 Obj-C 헤더로 뷰 계약을 노출한다([ADR-0006](adr/ADR-0006-swift-bridge-via-view-interfaces.md)).

### 대응표

| Clean Architecture | Crux | 이 프로젝트 | 위치 |
|---|---|---|---|
| Domain, UseCase | core | Interactor, 상태 | 공유 |
| Repository 프로토콜·구현 | core | 같음(예: `TodoApiClient`, [ADR-0014](adr/ADR-0014-write-requests-auth-problem-details.md)) | 공유 |
| OS API 경계 프로토콜 | effect·capability | 셸 기능(예: `HttpTransport`) | 공유 |
| 그 구현 | shell의 effect 처리 | 셸 기능 구현(Ktor 엔진, Keychain 등) | 플랫폼별 |
| View | shell 화면 | 뷰 | 플랫폼별 |
| Composition Root | shell 진입점 | 앱 조립 | 플랫폼별 |

### Crux에서 가져오지 않는 것

- 앱 전체를 리듀서 하나로 처리하는 구조. 상태와 로직은 RIB마다 Interactor가 갖는다.
- 바이너리 직렬화. 채널 메시지는 JSON이다.
- 화면 입력(클립보드, 파일 선택)을 셸 기능으로 처리하는 것. 뷰가 처리하고 결과만 액션으로 보낸다([ADR-0016](adr/ADR-0016-platform-input-as-view-action.md)).

### 용어

| 용어 | 뜻 |
|---|---|
| 셸 | 공유 코어 바깥에서 플랫폼 언어로 쓰는 부분 전체(뷰, 셸 기능 구현, 앱 진입점). Functional Core, Imperative Shell의 셸이고 Crux의 shell과 같다. |
| 셸 기능 | 셸이 구현하는 인터페이스(HTTP 전송, 보안 저장소, 시계 등). Crux의 effect·capability에 해당한다. Data 계층 중 OS API를 부르는 부분만 셸 기능이고, Repository와 응답 해석·재시도·캐시는 공유 코어에 둔다. |
| `ShellProvided` | 셸 기능 인터페이스에 붙이는 마커. 코드 이름은 역할 이름(`HttpTransport`, `SecureStorage`, `Clock`)만 쓰고, 생성기는 이 마커로 셸 기능을 알아본다. 코드에는 아직 없다(이슈 #10에서 추가). |

쓰지 않는 말: 포트(→ 셸 기능), 호스트(→ 셸), DataSource(UIKit과 겹침), Gateway, Service(Android와 겹침). 이미 채택한 ADR과 코드 이름(`ViewHost`, `LaunchRouter.launch(host)`)은 고치지 않는다.

## 구성 요소의 책임

| 구성 요소 | 하는 일 | 하지 않는 일 |
|---|---|---|
| **Interactor** | 비즈니스 로직, 도메인 상태, 활성 구간 동안의 비동기 작업. 뷰 입력(`XxxViewAction`)을 받아 해석하고 `presenter.render(state)`로 상태를 보낸다. `router`로 라우팅을 요청한다. | 다른 RIB의 Interactor나 자식 Router를 직접 쥐지 않는다. |
| **View** (`XxxViewContract`) | 상태를 그리고 원시 입력만 전달한다. 플랫폼 뷰나 채널 뷰가 계약을 구현한다. | 로직을 갖지 않는다. 공유 코드에 UI 툴킷 타입으로 등장하지 않는다([ADR-0004](adr/ADR-0004-opaque-view-controllable.md)). |
| **Presenter** (선택) | 뷰와 Interactor 사이에 변환이 많을 때만 따로 둔다(`Presenter<V>`). 생명주기는 없다. | 비즈니스 결정을 하지 않는다. |
| **Router** | 자식 RIB의 attach/detach와 트리 구조만 다룬다. 만들어질 때 `interactor.router = this`로 자신을 넣는다. | 비즈니스 판단을 하지 않는다. |
| **Builder** | Component를 만들고 Router·Interactor·뷰를 조립한다. 런타임 파라미터는 `build(...)`로 받는다. | 상태를 갖지 않는다. |
| **Component / Dependency** | Dependency는 부모가 제공해야 하는 것, Component는 이 RIB이 만들어 자식에게 넘기는 것이다([ADR-0003](adr/ADR-0003-manual-component-di.md)). | 의존성을 필요 이상으로 위 RIB에서 만들지 않는다. |
| **Worker** | Interactor 활성 구간에 맞춰 도는 작업. `start(interactor)` 뒤 활성일 때만 `didStart`가 불린다. | 뷰나 Router를 직접 다루지 않는다. |

## 뷰 계약 명명

뷰 계약은 해당 RIB 파일에 두고, 상태 한 벌과 액션으로 쓴다([ADR-0027](adr/ADR-0027-state-action-view-contracts.md)).

| 역할 | 이름 | 예 |
|---|---|---|
| Interactor → 뷰 | `@Serializable data class XxxViewState`, `render(state)` | `LoggedOutViewState(isLoading, errorMessage)` |
| 뷰 → Interactor | `@Serializable sealed interface XxxViewAction`, `actions` | `LoggedOutViewAction.LoginTapped(rawName)` |
| Router → 뷰 (자식 화면) | `enum class XxxSlot`, `show(child, slot)`/`hide(child)` | `LoggedInSlot { list, detail }` |
| 플랫폼 뷰가 구현하는 계약 | `typealias XxxViewContract = StateView<S, A>` 또는 `SlotView<S, A, Slot>` | `LoggedInDependency.makeLoggedInView(): LoggedInViewContract` |

- 상태·액션은 그대로 wire 타입이다. 웹·Android는 계약을 직접 구현하고, iOS는 `StateChannelView`/`SlotChannelView`가 채널로 넘긴다([ADR-0021](adr/ADR-0021-ios-boundary-via-channel.md)).
- Interactor는 `didBecomeActive`에서 `presenter.actions = ActionListener(::handle)`를 넣고 첫 상태를 그린다. `willResignActive`에서 `actions = null`로 비운다.
- 원본은 Builder가 구체 ViewController를 만들어 Presentable과 ViewControllable 역할을 함께 얻는다. 공유 코드는 플랫폼 클래스를 모르므로 `XxxDependency.makeXxxView()`가 계약을 돌려준다. 이 함수는 부모 Dependency를 거쳐 플랫폼이 구현하는 `RootDependency`까지 올라간다. 중앙 뷰 팩토리를 두지 않는 이유는 기능 모듈이 자기 뷰 계약만 알게 하려는 것이다. 이 이름은 플랫폼 구현 이름(`XxxScreen`, `WebXxxView`, SwiftUI `XxxView`)과 겹치지 않게 정했다.
- 뷰 계약은 메인 스레드에서만 부른다. 프레임워크가 가로챌 수 없는 호출 지점에서는 `checkMainThread()`를 쓴다([ADR-0007](adr/ADR-0007-injected-main-thread-check.md)). Interactor와 Worker의 `coroutineScope`는 메인 디스패처다.

## 라우팅 규약

- 모든 `routeToX()`에는 짝이 되는 `routeAwayFromX()`가 있다. 둘은 같은 소유자(부모 Interactor)가 호출한다.
- 자식이 부모에게 알릴 때는 Listener를 쓴다. 이때 "닫혔다" 같은 상태 통지가 아니라 사용자 의도(`didCompleteX`, `didRequestY`)로 표현한다. 다음 라우팅은 부모가 정한다.
- 의존성은 그것이 필요한 가장 낮은 RIB에서 만든다.
- `!!`는 쓰지 않는다. 계약 위반은 `check`/`require`로 메시지와 함께 실패시킨다.

## 생명주기 순서 (원본과 동일)

attach할 때 (`parent.attachChild(child)` 또는 `attachChild(child, tag)`):
1. 자식을 children에 추가
2. (확장) tag로 찾은 저장 상태를 자식 Interactor에 넘김
3. 자식 Interactor `activate()` → `didBecomeActive()`
4. 자식의 기존 하위 트리를 위에서 아래로 활성화
5. 자식 Router `load()` → 처음 한 번만 `didLoad()`. 고정 자식은 여기서 붙인다

detach할 때 (`parent.detachChild(child)`):
1. 자식 Interactor `deactivate()` → `willResignActive()` → 활성 스코프 취소
2. 자식의 하위 트리를 위에서 아래로 비활성화. 하위 트리는 떼지 않고 그대로 둔다
3. 자식을 children에서 제거 (붙어 있지 않았으면 아무 일도 없다)

루트 시작(`LaunchRouter.launch(host)`): 뷰 표시 → 활성화 → `load()`.
루트 종료(`shutdown()`, 원본의 `deinit`): 루트 비활성화 → 자식 전체 detach → 뷰 숨김.

모든 생명주기 호출은 단일 스레드에서 한다([ADR-0005](adr/ADR-0005-single-thread-lifecycle.md)).

## 셸 기능

OS API가 필요한 기능(저장소, 네트워크, 시간, 암호화 키)은 `expect/actual`로 공유 코드 안에 두지 않고, 공유 코드가 정의한 인터페이스를 셸이 구현한다([ADR-0017](adr/ADR-0017-platform-capabilities-as-shell-capabilities.md)).

- 인터페이스에 `ShellProvided`를 붙이고 역할 이름(`HttpTransport`, `SecureStorage`)을 쓴다.
- 코어 쪽은 `suspend` 함수, 값 인자, 값 결과다. 호출한 쪽이 처리할 실패는 결과 sealed의 case, 셸이 결과를 못 만든 경우는 기능별 예외 하나(설명 문자열), 취소는 `CancellationException`이다.
- Kotlin 셸(Android, 웹)은 `suspend` 인터페이스를 그대로 구현한다. Swift 셸(iOS·macOS)은 채널로 받는다: 공유 코드의 채널 어댑터(예: `ChannelSecureStorage`)가 `request`를 보내고, Swift는 스키마에서 생성한 `<이름>Shell` 프로토콜을 구현한다([ADR-0023](adr/ADR-0023-shell-calls-over-channel.md)).
- 오래 걸리는 일을 어느 스레드에서 돌릴지는 셸이 정한다. 부른 스레드를 막지 않는다.
- 시간 제한은 코어가 `withTimeout`으로 정한다. 시간 초과는 취소로 셸에 전해진다.
