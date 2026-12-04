# carti-RIBs-KMP

[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE.txt)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF.svg?logo=kotlin)](gradle/libs.versions.toml)
![Platforms](https://img.shields.io/badge/platforms-JVM%20%7C%20Android%20%7C%20iOS%20%7C%20macOS%20%7C%20JS-lightgrey.svg)

Uber RIBs(Router-Interactor-Builder) 아키텍처를 Kotlin Multiplatform 공유 코드로 옮긴 프레임워크입니다.

1. 셸(뷰, 셸 기능 구현, 앱 진입점)을 뺀 모든 로직을 모든 플랫폼에서 공유합니다.
2. 아키텍처는 RIBs입니다. 이름과 생명주기 순서는 [uber/RIBs-iOS](https://github.com/uber/RIBs-iOS)를 따릅니다([ADR-0010](docs/adr/ADR-0010-uber-ribs-ios-as-reference.md)).
3. 코어와 셸의 경계는 [Crux](https://github.com/redbadger/crux)를 참고합니다.

[carti-RIBs-Swift](https://github.com/carti1108/carti-RIBs-Swift)와는 같은 wire 프로토콜을 쓰는 두 코어 구현입니다. 코어와 같은 언어로 쓰는 셸(Android, 웹 JS)은 코어를 직접 호출하고, 다른 언어 셸은 채널로 메시지를 주고받습니다. 범위와 용어는 [아키텍처 규칙](docs/architecture.md#레퍼런스와-범위)에 있습니다.

- 비동기: Rx 없이 코루틴/Flow
- DI: Dagger 없이 수동 `Component` / `Dependency`
- View: 공유 코드는 뷰 계약 인터페이스만 알고, 화면은 플랫폼 어댑터가 맡음

## 요구 사항

| 항목 | 버전 |
|---|---|
| Kotlin | 2.3.21 (coroutines 1.10.2) |
| JDK (빌드) | 17 이상 (Android Studio 내장 JBR 가능) |
| Android | minSdk 24 |
| iOS / macOS | `iosArm64`, `iosSimulatorArm64`, `macosArm64`. Swift 어댑터는 iOS 17 / macOS 14 이상 |
| 웹 | Kotlin/JS (브라우저, Node.js) |

iOS/macOS 빌드는 Mac에서만 가능합니다. 아직 Maven·SPM으로 배포하지 않아 소스를 받아 빌드해서 씁니다.

## 빌드와 검증

```bash
./gradlew :ribs-core:check             # 테스트 + 공개 API 검사 + 공유 코드 규칙 검사
./gradlew :ribs-core:updateKotlinAbi   # 공개 API를 의도적으로 바꿨을 때 덤프 갱신
```

Android 타깃은 SDK 경로(`local.properties`의 `sdk.dir` 또는 `ANDROID_HOME`)가 필요합니다. Apple 타깃은 Mac에서만 빌드·테스트됩니다.

## 샘플

같은 로그인 → 할 일 목록 → 상세 RIB 트리(`samples/login-shared`)를 세 플랫폼에서 그립니다.

| 플랫폼 | 위치 | 어댑터 |
|---|---|---|
| iOS (SwiftUI, 채널) | [samples/ios-login-channel](samples/ios-login-channel/README.md) | `swift/RIBsKMPChannel` |
| Android (Compose) | [samples/android-login](samples/android-login/README.md) | `ribs-compose` |
| 웹 (React) | [samples/web-login](samples/web-login/README.md) | `ribs-web`, `react/ribs-react` |

실행 방법과 구조는 각 샘플의 README에 있습니다.

피처를 모듈로 나눈 구성은 [samples/multi-feature](samples/multi-feature/README.md)에 있습니다. 피처 4개를 `-api`/`-impl` 모듈로 나누고, 웹과 Android는 같은 공유 모듈을 바로 가져다 씁니다. iOS는 채널 프레임워크 하나와 생성 Swift 타입으로 그립니다.

## RIB 만들기

```bash
./gradlew newRib -Pname=Profile -Ppackage=com.example.profile -PkotlinDir=shared/src/commonMain/kotlin \
  -PswiftDir=ios/Sources -PcomposeDir=android/src/main/kotlin -PcomposePackage=com.example.android
```

공유 코드 RIB(상태·액션·뷰 계약, ADR-0027), 테스트, Compose 화면, 순수 SwiftUI 뷰를 만듭니다. iOS 채널 앱에 넣을 연결 코드는 태스크가 출력합니다. 이미 있는 파일은 덮어쓰지 않습니다. Claude Code에서는 `create-rib` 스킬이 이 태스크를 호출한 뒤 내용을 채웁니다.

완성된 예시는 [SampleRibs.kt](ribs-core/src/commonTest/kotlin/com/carti/ribs/sample/SampleRibs.kt)와 `samples/login-shared`에 있습니다.

## 문서

- [아키텍처 규칙](docs/architecture.md)
- [원본 대비 파일 비교](docs/upstream-comparison.md)
- [wire 명세(채널 메시지·값·버전)](docs/wire-format.md), [스키마 JSON](docs/schema-json.md)
- [wire 계약 쓰기(채널 타입 표, 스키마)](docs/wire-contract.md)
- [빌드 실측(웹 크기, 증분 빌드)](docs/building.md)
- [인수인계(이슈 #6 진행 상태, Mac에서 할 일)](docs/handoff.md)
- [ADR 목록](docs/adr/README.md)
- [작업 규칙](AGENTS.md)

## 라이선스

[uber/RIBs](https://github.com/uber/RIBs)(Copyright (c) 2017 Uber Technologies)의 설계와 API를 바탕으로 다시 구현한 파생 프로젝트이며, Apache License 2.0으로 배포합니다. 전문은 [LICENSE.txt](LICENSE.txt)를 참고하세요. Uber의 공식 프로젝트가 아닙니다.
