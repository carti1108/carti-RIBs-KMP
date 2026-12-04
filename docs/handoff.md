# 인수인계 (2026-12-04)

다음 작업자(사람이든 에이전트든)가 먼저 읽는 문서입니다. 지금 구조, 남은 확인, 일부러 단순하게 둔 곳, 검증 명령, CI를 적습니다.

## 지금 구조

- iOS·macOS는 wire 채널로 그립니다([ADR-0021](adr/ADR-0021-ios-boundary-via-channel.md)). Kotlin 프레임워크의 공개 표면은 앱 클래스 하나(`send`, `start`, `stop`, 생성자의 `onMessage`)이고, Swift는 스키마에서 생성한 타입(`ribs-swift-gen`)과 채널 런타임 `swift/RIBsKMPChannel`을 씁니다. Obj-C 헤더 경로(`RIBsKMPSwiftUI`, 셸 기능 콜백 어댑터)는 #41에서 지웠습니다.
- 뷰 계약은 `@Serializable` 상태 한 벌과 sealed 액션이고, 자식 화면이 있으면 슬롯 enum을 더합니다([ADR-0027](adr/ADR-0027-state-action-view-contracts.md)). 웹·Android는 계약을 직접 구현하고, iOS는 `StateChannelView`/`SlotChannelView`가 채널로 넘깁니다.
- 셸 기능(보안 저장소 등)은 Kotlin 셸은 `suspend` 인터페이스를 구현하고, Swift 셸은 채널 `request`를 받아 생성 `<이름>Shell` 프로토콜로 처리합니다([ADR-0023](adr/ADR-0023-shell-calls-over-channel.md)).
- 새 RIB은 `./gradlew newRib`(README "RIB 만들기")이나 `create-rib` 스킬로 만듭니다. iOS는 순수 뷰만 만들고 채널 앱 연결 코드를 출력합니다.

| 샘플 | 웹 | Android | iOS(채널) |
|---|---|---|---|
| login (`login-shared`) | `web-login` | `android-login` | `login-channel` + `ios-login-channel` |
| multi-feature | `export/web-app` | `android-app` | `export/ios-channel` + `ios-channel` |

## Mac에서 할 일

CI는 iOS 앱 빌드까지만 봅니다(UI 테스트는 CI에서 돌리지 않습니다). 아래는 사람이 시뮬레이터에서 확인합니다.

1. 로그인 채널 앱 상태 복원: 로그인하고 상세를 연 채 홈으로 보낸 뒤, Xcode에서 앱을 멈추고 다시 띄우면 같은 사용자와 상세로 돌아오는지(`@SceneStorage`, ADR-0008).
2. `newRib -PswiftDir=...`가 만든 `<Name>View.swift`와 출력된 화면 switch case를 채널 앱에 넣어 컴파일되는지.
3. 쓰기 요청과 401 처리는 iOS에서 확인하지 않았습니다. 쓰기 요청을 하는 iOS 피처가 없습니다.

## 알고 넘어갈 것

의도적으로 단순하게 둔 곳입니다. 해당 ADR에 이유가 있습니다.

- 샘플은 토큰을 발급하지 않아 앱이 `BearerTokenTransport`를 조립하지 않습니다(ADR-0015). 실제 앱은 로그인 결과와 플랫폼 저장소를 `token`·`refresh`로 넣습니다.
- 토큰 갱신을 시작한 요청이 취소되면 갱신도 취소되고 다음 요청이 다시 갱신합니다(ADR-0015 대안 5).
- `createTodo`의 401은 피처까지 오지 않습니다. 쓰는 피처가 없습니다.
- 요청 시간 제한은 `KtorHttpTransport` 기본 클라이언트의 15초 하나입니다(`installRequestTimeout`). 연결·소켓 시간 제한은 따로 두지 않고 엔진 기본값을 따릅니다.
- `vite.config.ts`가 Ktor JS의 `import('ws')`를 빈 모듈로 바꿉니다. 웹 샘플이 WebSocket을 쓰면 `ws`를 의존성으로 받습니다(`shortcut:` 주석).
- 웹 Vitest는 jsdom 한계 때문에 두 가지를 테스트 파일 안에서만 채웁니다. 전역 `AbortController`를 Node 것으로 되돌리고(Node `fetch`가 jsdom signal을 거부), `Blob.text()`를 `FileReader`로 채웁니다. 실제 브라우저 경로는 `todo-data`의 `jsBrowserTest`(ChromeHeadless)와 Tauri에서 확인했습니다.
- `todo-data`의 브라우저 테스트 서버(`karma.config.d/cross-origin-api.js`)는 고정 포트 47821을 씁니다(`TODO_API_TEST_PORT`로 바꿈). Node(`jsNodeTest`)에서는 이 테스트가 아무것도 하지 않습니다.
- multi-feature의 LoginDemo는 웹·Android에만 있습니다. iOS 채널로 옮기지 않았습니다.
- iOS에는 시스템 뒤로 가기가 없어 Root의 `backPressed` 액션을 보내지 않습니다. 화면마다 닫기·뒤로 버튼이 액션을 보냅니다.
- 아직 Maven·SPM으로 배포하지 않습니다. 배포는 남은 일 중 맨 마지막에 합니다.

## 검증 명령

```bash
./gradlew :ribs-core:check :ribs-testing:check :ribs-channel:check :ribs-swift-gen:check allTests   # 커밋 전 검사와 모든 멀티플랫폼 테스트
./gradlew :samples:multi-feature:android-app:connectedDebugAndroidTest   # 에뮬레이터 필요, CI에서 돌리지 않음
cd samples/multi-feature/export/web-app/react && npm ci && npm test && npm run build   # Kotlin/JS 라이브러리를 먼저 빌드
```

Windows 환경의 함정은 `docs/building.md`의 "Windows 호스트에서 되는 범위"에 있습니다(`npm run kotlin`, `local.properties`, 긴 경로).

## CI

`.github/workflows/ci.yml`(check, web, android)과 `.github/workflows/ios.yml`(ios)은 모든 브랜치 push와 포크 PR에서 돕니다. 같은 저장소 브랜치의 PR은 그 브랜치의 push로 이미 돌아서 `pull_request`로는 다시 돌리지 않습니다.

- `ci.yml`은 문서(`*.md`, `docs/`)만 바뀐 push에서 돌지 않습니다. `ios.yml`은 Swift·iOS 샘플·Swift에 노출되는 공유 Kotlin 코드·빌드 설정이 바뀔 때만 돕니다.
- UI 테스트(XCUITest, 에뮬레이터 계측 테스트)는 CI에서 돌리지 않습니다. Android 기기 테스트는 컴파일만 확인합니다.
- Gradle 캐시는 `gradle/actions/setup-gradle`이 잡마다 따로 저장하고, main이 아닌 브랜치에서는 읽기만 합니다. iOS 잡은 `~/.konan`을 `actions/cache`로 캐시합니다(키: `gradle/libs.versions.toml` 해시).

| 잡 | 내용 | 걸린 시간 |
|---|---|---|
| check | 커밋 전 검사 4모듈과 `allTests`(JVM, JS Node, ChromeHeadless) | 2분 3초 |
| web | Kotlin/JS 라이브러리, Vitest와 `npm run build`(web-login, multi-feature) | 1분 17초 |
| android | 앱 빌드와 기기 테스트 APK 컴파일 | 40초 |
| ios | XCFramework 2개(2분), Kotlin/Native 테스트(5초), `RIBsKMPChannel` `swift test`(25초), 채널 앱 2개 빌드(40초, 35초) | 4분 46초 |

시간은 캐시가 찬 상태의 PR #50 push 실행(2026-12-04)입니다. 캐시가 빈 첫 iOS 실행(2026-11, Obj-C 경로 시절)에서는 Kotlin 프레임워크만 6분 52초 걸렸습니다.
