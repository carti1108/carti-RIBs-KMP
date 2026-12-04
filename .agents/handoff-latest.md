# 🤝 Session Handoff: #11 4단계, Mac에서 채널 경로 실측과 ADR-0021 결정

> **상태 (2026-12-04)**: 3-1~3-4의 1·2번을 마쳤다. ADR-0021 채택(render는 중앙값 기준), ADR-0006 대체됨. 결과는 `docs/building.md` "채널 경로(ADR-0021) 실측". 이슈 #11·#8 코멘트(3-4의 3번)는 PR이 머지된 뒤 남긴다. 3-5는 그대로 남아 있다.

- **작성 시각 / 브랜치 / 기준 커밋**: `2026-12-04 03:16 UTC` / `docs/handoff-mac-11` / main `b1085fe`
- **새 세션 시작 프롬프트**: `/core-dev:handoff recall 후 .agents/handoff-latest.md의 "3. 남은 작업"을 1번부터 진행해`

## 1. 최종 목표 (Goal)

- ADR-0021(`docs/adr/ADR-0021-ios-boundary-via-channel.md`, 상태 "제안")을 **채택** 또는 **폐기**로 바꾼다. iOS·macOS 경계를 Obj-C 헤더(ADR-0006)에서 wire 채널과 생성 Swift 타입으로 옮길지 결정하는 문서다.
- 채택 조건 세 가지(`ADR-0021:14-17`)와 실측 기준(`ADR-0021:31-34`):
  1. `samples/ios-login`과 같은 흐름이 채널로 끝까지 돈다. 시뮬레이터에서 직접 확인한다. UI 테스트는 두지 않는다.
  2. Swift 화면 코드에 `KotlinArray`, `Int32` 캐스팅, `@ObjCName` 의존이 없다. **충족했다**(`samples/ios-login-channel/Sources/ChannelScreens.swift`).
  3. 실측을 `docs/building.md`에 기록하고 기준 안에 든다.
     - render 한 번(Kotlin 인코딩, 전달, Swift 디코딩) 4ms 이하. 조건은 Todo 100개, M1 시뮬레이터, Debug.
     - iOS 증분 빌드: 지금보다 3초 넘게 늘지 않는다(기준값 11.3초는 multi-feature로 잰 것, `docs/building.md:54-72`).
     - XCFramework 헤더가 지금보다 줄어든다.
- 추적: 이슈 #11, #8.

## 2. 완료된 작업 (Completed, 모두 main에 머지됨)

| PR | 내용 | 포인터 |
|---|---|---|
| #36 | RIB 뷰 계약을 채널 화면으로 구현하는 `ChannelView`·`ChannelViewHost`(ADR-0026) | `ribs-channel/src/commonMain/kotlin/com/carti/ribs/channel/ChannelView.kt` |
| #37 | `ChannelSecureStorage`(ADR-0023 첫 적용). 아직 쓰는 앱 없음 | `samples/multi-feature/data/secure-storage-channel/` |
| #38 | 로그인 샘플 채널 경로 Kotlin: 뷰 5개, wire 계약, `LoginChannelApp`(공개 표면 하나), 스키마 | `samples/login-channel/` (README에 화면·슬롯·액션 표) |
| #39 | 채널 경로 iOS 앱. 순수 뷰 세 파일은 ios-login과 같은 파일 | `samples/ios-login-channel/` (README) |
| #31 (#33~#35) | Swift 생성기 `ribs-swift-gen`, Swift 런타임 `swift/RIBsKMPChannel`(`ChannelStore`, `Wire`) | ADR-0025 |

- CI(iOS 잡)에서 `LoginChannel` XCFramework와 `ios-login-channel` 앱 빌드는 통과했다. 시뮬레이터 실행과 실측은 아직 아무도 하지 않았다.
- 같은 CI 잡 안의 첫 빌드 시간(참고값, 증분 아님): ios-login 앱 38초, ios-login-channel 앱 17초.

## 3. 남은 작업 (Next Steps, Mac에서)

### 3-1. 준비

```bash
git switch main && git pull
./gradlew :samples:login-shared:assembleLoginSharedDebugXCFramework :samples:login-channel:assembleLoginChannelDebugXCFramework
(cd samples/ios-login && tuist generate)          # 비교 기준: Obj-C 헤더 경로
(cd samples/ios-login-channel && tuist generate)  # 채널 경로
```

### 3-2. 조건 1: 시뮬레이터 흐름 확인 (두 앱 모두, 같은 순서)

1. 이름 `kim` → 로그인. 로딩 표시가 약 0.8초 보였다가 "kim님, 환영합니다"와 할 일 3개가 나온다.
2. 할 일 하나 탭 → 상세. 완료 토글 → 뒤로 → 목록에 완료가 반영된다.
3. 로그아웃 → 로그인 화면.
4. 이름 `fail` → "로그인에 실패했습니다".
5. 세션 초가 1초마다 오른다.

- 채널 앱이 어긋나면 Xcode 콘솔의 `assertionFailure("core rejected …" / "shell rejected …")`부터 본다. 메시지가 오가는 곳은 `samples/ios-login-channel/Sources/LoginChannelSampleApp.swift`의 `ChannelLink`다.

### 3-3. 조건 3: 실측

**(a) 헤더 크기**: 바로 잴 수 있다.

```bash
wc -l samples/login-shared/build/XCFrameworks/debug/LoginShared.xcframework/ios-arm64/LoginShared.framework/Headers/*.h
wc -l samples/login-channel/build/XCFrameworks/debug/LoginChannel.xcframework/ios-arm64/LoginChannel.framework/Headers/*.h
```

**(b) 증분 빌드**: `docs/building.md`의 "iOS 증분 빌드"와 같은 방법(데몬 뜬 상태, 벽시계 1회)으로 두 경로를 잰다.

- 고칠 곳: `samples/login-shared/.../LoggedOut.kt`의 Interactor 본문 문구 하나(두 경로가 같이 의존).
- Obj-C 경로: `./gradlew :samples:login-shared:assembleLoginSharedDebugXCFramework`
- 채널 경로: `./gradlew :samples:login-channel:assembleLoginChannelDebugXCFramework`
- 화면 계약(wire 타입)을 고쳤을 때만 생성 단계가 더 돈다: `./gradlew :samples:login-channel:generateLoginSwift`. 이 단계의 시간도 따로 적는다.
- 기준 11.3초는 multi-feature로 잰 값이다. **같은 Mac에서 login 두 경로를 나란히 재서 차이(+몇 초)를 기준 3초와 비교**하는 것을 권한다. 이렇게 바꿔 비교하면 ADR-0021 실측 기준 문구도 함께 고친다(아직 "제안" 상태라 고칠 수 있다).

**(c) render 4ms**: 아직 측정 장치가 없다. 먼저 이것부터 만들어야 한다.

- 막힌 점: 조건은 Todo 100개인데, 로그인 샘플의 목록은 `TodoStore` 기본값 3개다(`samples/login-shared/.../TodoStore.kt:13,30`). `LoggedIn.kt:69`가 `TodoStore()`를 직접 만들어 밖에서 바꿀 수 없다.
- 권하는 방법(하나를 골라 구현):
  1. **앱 안 계측**: `ios-login-channel`의 Debug 빌드에서 `ChannelLink.toShell`에 `ContinuousClock`이나 `os_signpost`를 둔다. `render` 메시지의 `store.receive` + `store.state(of:as:)` 디코딩 시간을 잰다. Kotlin 쪽 인코딩·전달은 `LoginChannelApp.send` 호출 전후로 잰다(액션 → render 왕복). 100개를 만들려면 `TodoStore`에 초기 목록을 넣을 길이 필요하다. `LoggedInDependency`에 `todoStore`를 올리거나 샘플 전용 생성자 인자를 두는 식이다. login-shared 공개 API가 바뀌므로 ABI 덤프는 없지만 Obj-C 헤더가 바뀐다는 점에 주의한다.
  2. **분리 벤치마크**: Kotlin/Native macOS 테스트(`:samples:login-channel:macosArm64Test`)로 `TodoListViewState(100개)` 인코딩과 `ChannelMessage.encode`를 재고, `swift/RIBsKMPChannel` 테스트에서 같은 JSON의 `ChannelStore.receive`와 디코딩을 잰다. 전달 비용(Kotlin String → Swift String)은 빠지므로 1보다 약하다.
- 측정은 Debug 빌드, M1 시뮬레이터, 여러 번(예: 20회) 재서 중앙값과 최댓값을 적는다.

### 3-4. 기록과 결정

1. `docs/building.md`에 "채널 경로(ADR-0021) 실측" 절을 추가한다. 측정 환경, 헤더 줄 수, 증분 빌드 표, render 중앙값·최댓값, 시뮬레이터 흐름 확인 결과를 적는다.
2. ADR-0021을 고친다.
   - 기준을 모두 충족하면 상태를 `채택`으로, ADR-0006을 `대체됨`으로 바꾼다(`docs/adr/README.md` 표도 함께).
   - 넘으면 `폐기`로 바꾸고 이유와 수치를 남긴다.
3. 이슈 #11 코멘트에 결과와 PR 링크를 남기고 닫는다. #8 추적 이슈의 하위 목록도 갱신한다.
4. 커밋 전 검사: `./gradlew :ribs-core:check :ribs-testing:check :ribs-channel:check :ribs-swift-gen:check`. 채널 샘플은 `:samples:login-channel:allTests`.

### 3-5. 채택한 경우에만 이어서 할 일 (지금 하지 않음)

- **재진입 차이**: 이 레포 `WireChannel`은 액션 처리 중 `receive`를 계약 위반으로 본다(`docs/wire-format.md` "채널"). carti-RIBs-Swift 코어는 큐에 넣어 처리한다.
- **로그아웃 뒤 화면 등록**: 로그아웃하면 TodoList·TodoDetail 채널 화면 등록이 남는다(`samples/login-channel/README.md` "알려진 한계").
- **`XxxChannelView` 생성**: 지금은 손으로 쓴다(ADR-0026 결과).
- **multi-feature를 채널로 옮기기**: `ChannelSecureStorage`의 첫 사용처가 된다.

## 4. 핵심 결정 및 막혔던 경로 (Key Decisions & Dead Ends)

- **확정된 결정**
  - wire 명세·픽스처는 이 레포가 가진다(ADR-0024, `docs/wire-format.md`, `docs/schema-json.md`).
  - Swift 셸 생성기도 이 레포에 있다(ADR-0025). carti-RIBs-Swift `bridge-gen`에 의존하지 않는다.
  - 채널 경로 코드는 별도 모듈에 둔다(`login-channel`, `secure-storage-channel`). 기존 Obj-C 헤더 경로 프레임워크에 kotlinx.serialization과 sealed가 들어가지 않게 하고, 비교 기준선을 지키려는 것이다.
  - UI 테스트는 CI에서 돌리지 않는다. 사용자가 지시했다. XCUITest와 Compose UI 테스트는 PR #30에서 삭제했다.
- **재시도 금지 (Dead Ends)**
  - XCUITest·UI 테스트를 다시 넣지 말 것. 사용자가 명시적으로 거부했다.
  - `xcodebuild -destination 'generic/platform=iOS Simulator'`에는 `ARCHS=arm64`가 필요하다. 없으면 x86_64 링크에서 실패한다. Kotlin XCFramework에 x86_64 시뮬레이터 슬라이스가 없기 때문이다.
  - 채널 어댑터를 Obj-C로 export되는 모듈(`secure-storage`, `login-shared`)에 넣지 말 것. 헤더 경계 규칙(#3)을 어기고 비교 기준선이 바뀐다.
  - 로그인 뒤 세션 타이머가 도는 테스트는 `runTest` 본문 안에서 `app.stop()`을 불러야 한다. `@AfterTest`에 두면 끝없이 돌다가 메모리가 부족해진다(`LoginChannelAppTest.appTest`).
  - 2026-12-04 GitHub Actions 장애로 push 실행이 10~15분 늦게 붙었다. 실행이 안 보여도 바로 수동 실행하지 말고 기다린다. 수동 실행은 늦게 온 push 실행에 의해 concurrency로 취소된다.

## 5. 워킹 트리 및 테스트 상태

- main `b1085fe` 기준 미커밋 변경 없음. 이 인수인계 파일만 `docs/handoff-mac-11` 브랜치에 있다.
- 마지막 CI(main, PR #39): CI(check·android·web)와 iOS(Kotlin/Native macOS 테스트, Swift 어댑터·채널 런타임 테스트, 앱 세 개 빌드) 모두 통과.
- 로컬(Windows) 마지막 실행: `:ribs-channel:check :ribs-swift-gen:check :samples:login-channel:allTests` 통과.
