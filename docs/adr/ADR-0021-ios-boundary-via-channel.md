### ADR-0021 iOS·macOS 경계를 wire 채널과 스키마에서 생성한 Swift 타입으로 바꾼다
- 상태: 채택 (2026-12-04, Mac 실측 후)
- 날짜: 2026-12-03
- 배경:
  - 지금 iOS 경계는 Obj-C 헤더를 거친다(ADR-0006, `docs/swift-api-review.md`). 그래서 다음 문제가 생긴다.
    - Kotlin `Int`는 Swift `Int32`, `List`는 `KotlinArray`가 된다.
    - sealed는 Swift `switch`에서 모든 경우를 다뤘는지 확인되지 않는다. 그래서 "Swift 경계에 sealed를 두지 않는다"는 규칙을 만들었다(이슈 #3).
    - 셀렉터가 겹치지 않도록 `@ObjCName`을 손으로 고정한다(이 레포 24곳, KeyManage 18곳).
  - 이슈 #9·#14로 Kotlin 코어가 wire v1을 말하게 됐다. carti-RIBs-Swift 셸과 같은 메시지를 주고받는다(ADR-0019, ADR-0020). 화면 계약에서 스키마 JSON도 만든다(`WireSchema`).
    - Android·웹은 직접 호출을 유지한다(이슈 #8 결정). 그래서 이 결정은 iOS·macOS만 다룬다.
  - 이 레포의 생성기 `ribs-swift-gen`(ADR-0025)이 Kotlin 스키마에서 Swift 셸 타입(망라되는 enum, `Date`, `[T]`)을 만든다.
- 결정:
  - iOS·macOS 셸은 채널로 코어와 말한다. Obj-C 헤더로 내보내는 공개 표면은 `send(String)`·`onMessage` 두 개다. 화면 상태·액션 타입은 Kotlin 스키마에서 생성한 Swift 타입을 쓴다.
  - 기존 뷰 인터페이스 경로(ADR-0006)는 아래 확인을 마칠 때까지 남겨 두고, 두 경로를 나란히 비교한다. 확인이 끝나면 이 ADR을 `채택`으로 바꾸고 ADR-0006을 `대체됨`으로 바꾼다. 실측이 기준을 넘으면 `폐기`로 바꾸고 이유를 남긴다.
    1. `samples/ios-login`이 채널로 로그인 흐름(성공·실패·로그아웃)을 마친다. 시뮬레이터에서 직접 확인하고 `docs/building.md`에 적는다. UI 테스트는 두지 않는다.
    2. Swift 화면 코드에 `KotlinArray`, `Int32` 캐스팅, `@ObjCName` 의존이 없다.
    3. 실측을 `docs/building.md`에 기록하고 기준 안에 든다. 기준은 아래 "실측 기준"이다.
- 비교:

  | 항목 | 지금(ADR-0006, Obj-C 헤더) | 채널(이 제안) | 근거·상태 |
  |---|---|---|---|
  | 경계 타입 | `Int32`, `KotlinArray`, 망라되지 않는 sealed | 생성 Swift 타입. `Int`, `[T]`, 망라되는 enum, `Date` | 생성기는 `ribs-swift-gen`(ADR-0025, #31) |
  | 경계 규칙(#3) | 필요(sealed 금지, `@ObjCName` 고정) | 필요 없음. 뷰 계약은 wire 규칙(ADR-0020)을 따른다 | |
  | 공개 API 크기 | export한 `ribs-core`, 뷰 계약, 코루틴 타입 14개가 헤더에 나온다 | 채널 진입점 2개 | 헤더 줄 수는 Mac에서 잰다 |
  | 직렬화 비용 | 없음. 객체를 그대로 넘긴다 | render마다 상태 전체를 JSON으로 인코딩해 보내고, Swift가 디코딩한다 | 미측정 |
  | 디버깅 | Kotlin·Swift 디버거를 오간다 | 메시지 로그로 경계 전체를 볼 수 있다. 픽스처로 재현할 수 있다 | |
  | 빌드 시간 | 링크 2개가 증분 빌드 11~12초를 차지한다(`docs/building.md`) | 링크는 그대로다. Swift 생성 단계가 하나 는다 | 미측정 |
  | 셸 코드 | 화면마다 뷰 인터페이스와 리스너를 손으로 구현한다 | 생성된 타입과 디스패처. 손으로 쓰는 것은 화면 뷰뿐이다 | carti-RIBs-Swift Android 샘플(#41)이 같은 방식이다 |
  | 셸 기능(ADR-0017) | 콜백 인터페이스와 어댑터 | `request`·`response` 메시지. 셸 기능 프록시는 carti-RIBs-Swift #45 | |

- 실측 기준:
  - render 한 번의 Kotlin 인코딩, 전달, Swift 디코딩을 합쳐 4ms 이하(20회 중앙값). 조건은 Todo 목록 100개, M1 시뮬레이터, Debug 빌드. 60Hz 한 프레임(16.7ms)의 4분의 1로, 레이아웃과 그리기에 쓸 시간을 남긴다.
  - iOS 증분 빌드: 피처 impl 본문을 고쳤을 때 지금 11.3초에서 3초 넘게 늘지 않는다. 3초는 약 25%다. Swift 생성 단계는 스키마가 바뀔 때만 돈다.
  - XCFramework 헤더: 지금보다 줄어든다
- 실측 결과(`docs/building.md` "채널 경로(ADR-0021) 실측", 2026-12-04):
  - 조건 1: `samples/ios-login-channel`이 `samples/ios-login`과 같은 흐름(로그인 성공·실패·빈 이름, 상세 토글, 로그아웃, 세션 타이머)을 시뮬레이터에서 마쳤다.
  - 조건 2: `ChannelScreens.swift`에 `KotlinArray`, `Int32` 캐스팅, `@ObjCName`이 없다. 실측용 Debug 진입점에만 `Int32` 변환이 하나 있다.
  - render: 로그인 샘플 Todo 100개로 쟀다(multi-feature 대신 같은 모양의 목록). 완료 토글 액션의 왕복 전체가 중앙값 3.39ms, 최댓값 6.79ms다. 액션 처리와 상세 화면 render까지 들어간 위쪽 경계다. 20회 중 6회가 4ms를 넘었다. 셸 몫(받기 + 디코딩)은 중앙값 1.62ms, 최댓값 2.94ms다. 소유자 결정으로 중앙값을 기준으로 삼아 충족으로 판정했다.
  - 증분 빌드: 같은 Mac에서 login 두 경로를 나란히 쟀다. 피처 본문 수정 시 Obj-C 헤더 경로 11.7~13.5초, 채널 경로 11.9~13.9초로 +0.2~0.4초다. 계약을 바꿨을 때만 도는 Swift 생성 단계는 2.5~3.5초다.
  - 헤더: `LoginShared` 1,834줄에서 `LoginChannel` 271줄로 줄었다.
- 고려했던 대안:
  (1) 지금대로 둔다(ADR-0006 유지): 추가 작업이 없다. 대신 Swift 화면 코드가 `Int32`·`KotlinArray`를 계속 다루고, 계약이 늘 때마다 `@ObjCName`과 경계 규칙을 손으로 지켜야 한다. Swift 셸과 Kotlin 셸이 같은 셸 런타임을 쓴다는 #8의 목표에도 닿지 않는다. 실측 기준을 넘으면 이 대안으로 돌아간다.
  (2) 채널은 쓰되 Swift 셸 타입을 손으로 쓴다: 생성기를 만들지 않아도 된다. 대신 계약마다 Swift 타입과 코덱을 두 번 쓰게 되고, 어긋나도 컴파일러가 알려 주지 않는다. 공용 픽스처로 일부만 잡는다. 기각.
  (3) SKIE, KMP-NativeCoroutines, Swift Export: ADR-0006에서 기각했다. 그 이유(비공식 툴체인 종속, 의존성 증가, 실험 단계)가 바뀌지 않아 다시 비교하지 않는다.
- 결과:
  - `swift/RIBsKMPSwiftUI`의 `RIBScreenSlot`이 `screenId`로 화면 상태를 찾게 바뀐다. 메인 스레드로 넘기는 규칙(ADR-0007)은 채널 런타임이 맡는다.
  - iOS export 모듈이 뷰 계약 대신 채널을 내보낸다. `docs/swift-api-review.md`의 경계 규칙은 채널 경로에는 적용되지 않는다.
  - 남은 위험: 상태 전체 스냅숏이라 큰 목록은 render 비용이 커진다. 차이만 보내기는 wire v1에 없다. Todo 100개에서 이미 20회 중 6회가 4ms를 넘었으므로, 목록이 이보다 커지는 화면은 다시 잰다.
- 관련: ADR-0006, ADR-0007, ADR-0017, ADR-0019, ADR-0020, ADR-0025, 이슈 #3·#8·#11·#31, carti-RIBs-Swift #41·#45
