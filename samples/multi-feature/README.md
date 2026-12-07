# 피처 4개 모듈화 샘플

로그인·가입·할 일·설정 피처를 Gradle 모듈로 나누고, 세 플랫폼이 각자 방식으로 가져다 쓰는 샘플입니다.

```
feature/<이름>-api    계약: 뷰 계약, Dependency, Listener, Buildable
feature/<이름>-impl   Builder·Interactor·Router (-api만 의존). commonTest가 화면 테스트(Tests)
feature/<이름>-testing  자기 -api 계약의 대역(가짜 뷰, Listener Spy, Buildable Mock)
core/domain/<영역>-domain              Entity, Repository 인터페이스, UseCase (auth, todo)
core/data/<영역>-data                  Repository 구현, DataSource 인터페이스, DTO→Entity 변환
core/infrastructure/<영역>-infrastructure  DataSource 구현. todo: TodoApiClient, SampleTodoServer. auth: 보안 저장소에 세션 저장
core/infrastructure/network-infrastructure  HttpTransport(Ktor), BearerTokenTransport, ProblemDetails
core/infrastructure/secure-storage-infrastructure  보안 저장소 셸 기능(SecureStorage) 인터페이스
core/infrastructure/secure-storage-channel-infrastructure  채널을 쓰는 셸용 어댑터(ChannelSecureStorage, ADR-0023). iOS 채널 앱이 쓴다
core/testing/<영역>-testing             손으로 만든 대역(UseCase Stub·Spy, Repository·DataSource Fake). auth, todo, network
app-root              루트 RIB. impl과 Core 구현을 아는 유일한 모듈. MultiFeatureApp
example               화면 하나만 띄우는 Example 조립(ScreenExample). UseCase는 Core Testing 대역
export/web-app        웹 뷰 구현(Kotlin/JS)과 React 앱(react/), Tauri 셸(tauri/)
android-app           Compose 앱. 묶음 없이 app-root를 바로 의존
android-ui            피처 화면의 Compose 구현. android-app과 android-example이 같이 쓴다
android-example       화면별 Example 앱. 화면마다 런처 아이콘(로그인·가입·할 일·설정 Example)
export/ios-channel    iOS용 채널 프레임워크(MultiFeatureChannel). 공개 표면은 MultiFeatureChannelApp 하나
ios-channel/          Tuist. SwiftUI 채널 앱(생성 Swift 타입, Keychain 셸 기능)
```

화면 흐름: 로그인 ⇄ 가입 → 할 일 → 설정(할 일 위에 겹침) → 로그아웃. 설정을 닫으면 할 일 RIB이 붙어 있던 그대로 돌아옵니다.

할 일 목록은 RIB이 활성화될 때 `LoadTodosUseCase`로 불러오고 `ObserveTodosUseCase`로 구독합니다. 목록 캐시는 할 일 RIB을 붙일 때마다 새로 만드는 `TodoRepositoryImpl`에 있습니다. 실패하면 오류와 다시 시도 버튼을 보여 주고, RIB이 떨어지면 요청이 취소됩니다. 서버가 401을 주면 오류 없이 로그인 화면으로 돌아갑니다(ADR-0015).

웹 할 일 화면은 목록 복사(클립보드)와 텍스트 파일 선택·끌어다 놓기를 지원합니다. 뷰가 브라우저 API를 부르고 결과 하나만 코어에 넘깁니다. 파일은 앞 64KB만 읽고 한 번에 100줄까지 더합니다(ADR-0016). 서버 주소를 주면 Ktor로 실제 요청을 보내고, 주지 않으면 네트워크 없이 `SampleTodoServer`의 JSON을 씁니다(ADR-0012, ADR-0013).

| 플랫폼 | 서버 주소 | 없을 때 |
|---|---|---|
| 웹 | 항상 같은 출처의 `/api` (`react/public/api/todos`) | - |
| Android | 인텐트 값 `todoBaseUrl` (`adb shell am start -n com.carti.ribs.samples.multi.android/.MainActivity --es todoBaseUrl http://10.0.2.2:8080/api`) | 샘플 서버 |
| iOS | 실행 인자 `-todoBaseURL <주소>` | 샘플 서버 |

## 모듈 경계

- 피처끼리는 서로를 모릅니다. 루트 Router는 `-api`의 `XxxBuildable`과 `ViewableRouting`만 보고, impl의 Builder는 `MultiFeatureApp`에서 넣습니다.
- 피처마다 `XxxDependency`에 자기 뷰 생성 함수를 선언하고, `RootDependency`는 그것들을 합치기만 합니다. 플랫폼은 `RootDependency` 하나를 구현합니다.
- 모듈 의존 규칙(ADR-0029)은 `./gradlew checkModuleDependencies`가 각 모듈의 `project(...)` 선언으로 검사하고, `:ribs-core:check`에 묶여 있습니다.
- 피처는 Domain의 UseCase와 Entity만 봅니다(ADR-0029). Repository·DataSource 구현과 `UseCaseImpl`은 `MultiFeatureApp`(Composition Root)만 만듭니다. 그래서 `RootDependency`는 피처마다 뷰 부분(`XxxViewFactory`)만 받습니다.
- 로그인·가입은 세션 저장이 끝난 뒤 할 일 화면으로 넘어갑니다. 저장에 실패해도 넘어갑니다.
- iOS 프레임워크는 하나만 만듭니다. 피처별로 나누면 Kotlin 런타임과 `ribs-core` 타입이 프레임워크마다 따로 생겨 트리를 연결할 수 없습니다. 대신 Swift 쪽을 Tuist 정적 프레임워크로 피처별로 나눕니다.

## 실행

```bash
./gradlew :samples:multi-feature:app-root:allTests                     # 공유 흐름(JVM·JS 등)
./gradlew :samples:multi-feature:feature:todo-impl:allTests             # 화면 하나의 Interactor. UseCase는 Core 대역으로 바꿔 넣는다
./gradlew :samples:multi-feature:core:infrastructure:todo-infrastructure:allTests  # 할 일 API. jsBrowserTest는 ChromeHeadless로 다른 출처 API(127.0.0.1:47821)에 요청
./gradlew :samples:multi-feature:core:infrastructure:network-infrastructure:allTests  # HTTP 전송(Ktor)
./gradlew :samples:multi-feature:core:data:todo-data:allTests :samples:multi-feature:core:domain:todo-domain:allTests  # Core 계층(auth도 같은 모양)
./gradlew :samples:multi-feature:android-app:connectedDebugAndroidTest  # 기기 테스트(Keystore·Ktor). 에뮬레이터 필요, CI에서는 돌리지 않음

cd samples/multi-feature/export/web-app/react
npm install && npm run kotlin && npm test   # Windows에서는 npm run kotlin 대신 그 안의 gradlew 태스크를 직접 실행
npm run dev   # http://localhost:5173/?example=todo 처럼 열면 화면 하나만 Example로 띄운다(login, signup, todo, settings)

npm run build && cd ../tauri && npm ci && npx tauri build --no-bundle   # 웹 번들(react/dist)을 Tauri 웹뷰로. docs/building.md "Tauri"
```

iOS는 채널 경로 앱입니다(ADR-0021, ADR-0027). Mac에서만 됩니다.

```bash
./gradlew :samples:multi-feature:export:ios-channel:assembleMultiFeatureChannelDebugXCFramework
cd samples/multi-feature/ios-channel && tuist generate
./gradlew :samples:multi-feature:export:ios-channel:generateChannelSwift   # 화면 계약을 바꾸면 생성 Swift를 다시 만든다
```

- `export/ios-channel`(Kotlin): `MultiFeatureChannelApp` 하나만 내보낸다. 뷰는 범용 채널 뷰, 로그인 이름 저장은 셸 기능 `SecureStorage`(ADR-0023).
- `ios-channel`(Swift): `ChannelStore`로 화면 트리를 그리고, Keychain이 생성 프로토콜 `SecureStorageShell`을 구현한다. 설정은 Root의 `overlay` 슬롯에 와서 할 일 위에 보인다.

## 확인 상태

- 공유 흐름: JVM·JS 테스트 통과 (`MultiFeatureAppTest` 23개)
- 데이터 계층: JVM·JS 공통 45개, JVM 전용 실제 OkHttp `KtorHttpTransportJvmTest` 5개, 브라우저 전용 다른 출처 `CrossOriginApiBrowserTest` 5개
- 웹: Vitest(테스트 서버로 실제 요청, 클립보드·파일 입력 포함) 11개·tsc 통과
- Android: 에뮬레이터(API 37) 계측 테스트 6개 통과(기기 안 서버로 실제 요청: 화면 흐름 1개, 쓰기 요청·401 분류 3개)
- iOS: Mac(Xcode 27, iPhone 17 시뮬레이터)에서 XCUITest 2개 통과(샘플 서버 경로). `-todoBaseURL http://127.0.0.1:<포트>/api`로 Darwin 엔진 실제 요청, 서버가 내려갔을 때 오류·다시 시도를 손으로 확인(ATS 예외 불필요)

## Example

화면 하나만 실제 Builder·Interactor로 띄우고, UseCase는 Core Testing 대역(`FakeAuthRepository`, `FakeTodoRepository`)과 Domain `UseCaseImpl`로 채웁니다(ADR-0029). 네트워크와 저장소 없이 돕니다. 부모에게 가는 알림(로그인 완료, 설정 열기)은 Spy가 받고 화면은 바뀌지 않습니다.

- Android: `./gradlew :samples:multi-feature:android-example:installDebug` 후 화면별 런처 아이콘
- 웹: `?example=<화면>`
- iOS: 화면별 Tuist Example 타깃은 아직 없습니다(Mac에서 후속 작업)
