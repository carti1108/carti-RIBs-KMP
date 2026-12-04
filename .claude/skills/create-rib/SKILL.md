---
name: create-rib
description: carti-RIBs-KMP 프레임워크로 새 RIB을 만든다. "RIB 만들어줘", "새 화면 RIB 추가", "create rib"처럼 RIB(Builder·Interactor·Router·뷰 계약) 생성을 요청할 때 사용한다. 뼈대는 `./gradlew newRib`가 만들고, 이 스킬은 요구사항에 맞게 로직·뷰 계약·부모 연결·테스트를 채운다.
---

# create-rib

뼈대 생성은 Gradle 태스크에 맡기고, 요구사항에 맞는 내용만 채운다. 템플릿을 손으로 다시 쓰지 않는다.

## 1. 정보 확인

사용자에게 없는 것만 묻는다.
- RIB 이름(PascalCase)과 패키지
- 공유 코드 소스 루트(`.../src/commonMain/kotlin`)
- 플랫폼 화면이 필요한지: iOS(`swiftDir`), Android(`composeDir`, `composePackage`)
- 부모 RIB이 무엇인지, 부모에게 알릴 사용자 의도가 무엇인지

## 2. 뼈대 생성

레포 루트에서 실행한다. 이미 있는 파일은 덮어쓰지 않고 실패한다.

```bash
./gradlew newRib -Pname=<Name> -Ppackage=<package> -PkotlinDir=<commonMain 루트> \
  [-PswiftDir=<dir>] [-PcomposeDir=<dir> -PcomposePackage=<package>]
```

공유 모듈에 kotlinx-serialization 플러그인이 있어야 한다. `-PswiftDir`를 주면 순수 SwiftUI 뷰만 만들고, 채널 앱에 넣을 연결 코드(채널 뷰 생성, 스키마 `Feature`, 화면 switch case)를 출력한다.

## 3. 내용 채우기

docs/architecture.md를 기준으로 한다. 꼭 지킬 것:
- 구조는 RIBs-iOS 템플릿을 따른다(ADR-0010). Interactor는 `PresentableInteractor<XxxPresentable>`, Router는 `ViewableRouter<XxxInteractor, XxxPresentable>`이고, Router `init`에서 `interactor.router = this`로 자신을 넣는다.
- 뷰 계약은 ADR-0027을 따른다. `@Serializable data class XxxViewState`(화면 상태 한 벌)와 `@Serializable sealed interface XxxViewAction`(사용자 입력)을 두고, `typealias XxxViewContract = StateView<XxxViewState, XxxViewAction>`로 묶는다. 자식 화면을 붙이면 `enum class XxxSlot`을 두고 `SlotView<XxxViewState, XxxViewAction, XxxSlot>`로 바꾼다. 상태·액션은 그대로 wire 타입이므로 플랫폼 타입을 넣지 않는다. Interactor는 `didBecomeActive`에서 `presenter.actions = ActionListener(::handle)`를 넣고 첫 상태를 그리며, `willResignActive`에서 `actions = null`로 비운다. 입력 검증은 Interactor가 한다. 템플릿의 `title`/`CloseTapped`를 실제 요구로 바꾼다.
- 플랫폼 뷰는 순수 뷰와 어댑터로 나눈다(ADR-0011). 순수 뷰(`XxxView`)는 값과 콜백만 받고 공유 모듈·`ribs-*`를 import하지 않으며 Preview를 둔다. Android 어댑터(`XxxScreen`)는 뷰 계약을 구현하고 상태를 순수 뷰 인자로 풀어 넘기며 입력을 `actions?.onAction(...)`으로 보낸다. 자식 화면 슬롯은 순수 뷰에 Compose는 `child: @Composable () -> Unit`, SwiftUI는 `@ViewBuilder child: () -> Child`로 넘긴다.
- iOS는 채널로 그린다(ADR-0021). Kotlin 채널 앱 Component가 `StateChannelView`(슬롯이 있으면 `SlotChannelView`)를 만들고, 채널 계약 스키마에 `WireSchema.Feature`를 더한 뒤 Swift 타입을 다시 생성한다. Swift 어댑터는 채널 앱 화면 switch의 case 하나로, 생성 타입 상태를 풀어 순수 뷰에 넘기고 `store.send(XxxViewAction.…, to: id)`로 입력을 보낸다. 생성 타입을 순수 뷰 값으로 바꾸는 일(`Todo` → `TodoRow`)도 이 case가 한다.
- 자식 → 부모는 `XxxListener`에 사용자 의도(`didRequest…`, `didComplete…`)로 표현하고, 라우팅은 부모가 한다.
- `Dependency`에는 부모가 줘야 하는 것만 둔다. 여러 자식이 함께 쓰는 객체는 부모 Component에서 `shared { }`로 만든다.
- 비동기 작업은 Interactor `coroutineScope`(메인)에서 띄운다. 활성 구간 동안 도는 작업은 `Worker`를 만들어 `didBecomeActive`에서 `worker.start(this)`하고, `didStart`에서 `coroutineScope`(메인)에 띄운다. 복원 상태는 `didBecomeActive`에서 `savedInstanceState`로 읽는다.
- 저장할 상태가 있으면 `onSaveInstanceState`에 String·Long·Double·Boolean·List만 넣는다(ADR-0008).
- 뒤로 가기로 닫혀야 하는 자식이면 부모 Interactor의 `handleBackPress`에서 자식을 떼고 true를 돌려준다.

## 4. 부모 연결

- 부모 Component가 새 `XxxDependency`를 구현하게 한다.
- 부모 Router에 `routeToXxx()` / `routeAwayFromXxx()` 짝을 만든다.
- 부모 Component는 `makeXxxView()`를 만들 수 없으므로 부모 `Dependency`에 같은 함수를 선언해 위로 넘긴다. 최상단 `RootDependency`를 구현하는 플랫폼 `AppComponent`(Android·Web·iOS)에 실제 뷰 생성을 추가한다.
- 다른 RIB의 Dependency나 중앙 팩토리에 끼워 넣지 않는다. 각 RIB은 자기 Dependency에 선언된 것만 본다.

## 5. 검증

테스트를 먼저 요구사항에 맞게 고친 뒤(RED) 구현을 채운다(GREEN).
- 공유 코드: `./gradlew :<module>:allTests`
- iOS 화면을 만들었으면 앱 빌드, Android 화면을 만들었으면 `assembleDebug`
- 끝나면 `./gradlew check`
