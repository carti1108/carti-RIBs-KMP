### ADR-0017 플랫폼 기능은 `expect/actual`이 아니라 셸 기능으로 두고, 코어는 suspend 인터페이스로 부른다
- 상태: 채택 (Swift 셸의 콜백 인터페이스·`ShellCall`은 ADR-0021·ADR-0023이 대체)
- 날짜: 2026-12-02
- 배경:
  - 공유 코드에는 `expect/actual`을 두지 않는다(AGENTS.md). 그런데 보안 저장소·암호화 키처럼 OS API가 필요한 기능을 어디에 둘지 정한 규칙이 없다. `HttpTransport`(ADR-0013)만 그런 모양이었고, 규칙으로 적힌 적은 없다.
  - KeyManage KMP 전환(`research/kmp-migration`)은 플랫폼 기능을 Kotlin/Native에서 직접 불렀다. 시뮬레이터에서 `SecItem*`이 `-25291`, 앱 번들 없이 `-34018`을 냈고, CryptoKit은 Swift 전용이라 부를 수 없었으며, Android는 PBKDF2 60만 회가 호출 스레드에서 돌아 ANR이 났다.
  - Crux는 코어가 I/O를 하지 않고 플랫폼 기능을 셸에 요청한다. carti-RIBs-Swift #45가 같은 모델(오류는 결과 타입 안의 case, 플랫폼이 만드는 오류는 전송 오류만)을 채널 메시지로 만든다. 이 레포는 이슈 #8·#10에서 이를 따르기로 했다.
  - Swift 경계에는 suspend를 두지 않는다(ADR-0006). Swift가 Kotlin `suspend` 인터페이스를 구현하면 completion handler가 되고 취소가 전해지지 않는다(`docs/swift-api-review.md`).
- 결정:
  - **셸 기능**은 화면과 무관하게 OS API가 필요한 기능(저장소, 네트워크, 시간, 암호화 키)이다. 공유 코드가 인터페이스를 정의하고 셸이 구현한다. 인터페이스에는 마커 `com.carti.ribs.ShellProvided`를 붙이고, 이름은 역할 이름(`HttpTransport`, `SecureStorage`)만 쓴다. 화면 입력(클립보드, 파일 선택)은 셸 기능이 아니다(ADR-0016 유지).
  - **코어가 보는 모양**: `suspend` 함수, 값 인자, 값 결과.
    - 호출한 쪽이 처리해야 하는 실패(거부, 없음 등)는 결과 sealed 타입의 case로 둔다.
    - 셸이 결과를 만들지 못한 경우(연결 실패, OS 오류 코드 등)는 기능마다 예외 하나(`HttpTransportException`, `SecureStorageException`)로 던지고 설명 문자열만 담는다. 플랫폼 오류 타입은 공유 코드로 넘어오지 않는다.
    - 취소는 `CancellationException`이다. 전송 오류 예외로 감싸지 않는다.
  - **셸 구현 방식은 셸 언어에 따른다**(직접 호출과 채널 규칙, `docs/architecture.md`).
    - Kotlin 셸(Android, 웹 Kotlin/JS): `suspend` 인터페이스를 그대로 구현한다. 코루틴 취소가 구현까지 그대로 전해진다.
    - Swift 셸(Obj-C 헤더 경계): 공유 코드가 같은 기능의 **콜백 인터페이스**를 함께 정의한다. 메서드는 suspend가 아니며, 결과 case마다 메서드가 하나씩 있는 응답 객체와 `transportFailed(message)`를 받고, 취소용 `ShellCall`을 돌려준다. 공유 코드의 어댑터가 이것을 `suspend` 인터페이스로 바꾼다. 코루틴이 취소되면 어댑터가 `ShellCall.cancel()`을 부르고, 그 뒤에 온 응답은 버린다. sealed와 suspend가 Swift 경계를 건너지 않는다.
    - 채널을 쓰는 셸(#9·#11)은 요청·응답 메시지로 같은 일을 한다. 그때 콜백 인터페이스를 채널 어댑터로 바꾼다.
  - **스레드**: 코어는 메인 디스패처에서 셸 기능을 부른다. 오래 걸리는 일(키 유도, 디스크·키체인 접근)을 어느 스레드에서 돌릴지는 셸 구현이 정하고, 부른 스레드를 막지 않는다. 콜백 응답은 어느 스레드에서 와도 되며, 어댑터가 호출한 코루틴의 디스패처로 돌려보낸다. 응답은 한 번만 하고, 두 번째 응답부터는 버린다.
  - **시간 제한**: 셸 기능 자체에는 시간 제한을 두지 않는다. 기다릴 수 있는 시간은 코어가 정하고 `withTimeout`으로 끝낸다. 시간 초과는 취소이므로 셸 구현까지 전해진다. 셸이 스스로 판단한 시간 초과(예: 네트워크 엔진 시간 초과)는 전송 오류다.
- 고려했던 대안:
  (1) `expect/actual`로 플랫폼 구현을 공유 모듈 안에 두기: 조립이 단순하다. 대신 Apple API를 Kotlin/Native로 불러야 하고(KeyManage의 Keychain 오류, CryptoKit 불가), 스레드 선택이 공유 코드에 들어온다. AGENTS.md도 금지한다. 기각.
  (2) Swift 셸도 `suspend` 인터페이스를 그대로 구현하기: 인터페이스가 하나로 끝난다. 대신 Swift에 completion handler가 노출되고 취소가 전해지지 않으며, 결과 sealed가 Swift 경계를 건넌다(ADR-0006, 이슈 #3). 기각.
  (3) 모든 셸이 콜백 인터페이스만 구현하기: 셸 쪽 모양이 하나다. 대신 Android·웹 Kotlin 셸이 코루틴을 쓰지 못하고 콜백을 손으로 이어야 하며, 이미 `suspend`인 `HttpTransport`와 어긋난다. 기각.
  (4) 결과를 `Result<T>`나 예외 하나로만 알리기: 타입이 적다. 대신 "거부"처럼 화면이 처리해야 하는 실패와 "셸이 고장 남"이 구분되지 않는다. carti-RIBs-Swift #45 모델과도 다르다. 기각.
  (5) 셸 기능마다 기본 시간 제한 두기: 응답 없는 셸을 막는다. 대신 사용자 인증(생체 인증 대화상자)처럼 오래 걸리는 게 정상인 기능이 있고, 적절한 시간은 호출하는 화면만 안다. 기각.
- 결과:
  - 셸 기능을 부르는 Interactor·Repository 테스트는 손으로 만든 가짜 구현으로 결과 case, 전송 오류, 취소를 확인한다.
  - Swift 셸은 기능마다 콜백 인터페이스와 응답 객체가 하나씩 더 생긴다. 어댑터는 공유 코드에 기능마다 하나 있다.
  - `ShellProvided`·`ShellCall`이 `ribs-core` 공개 API에 더해진다.
  - 첫 적용은 multi-feature 샘플의 보안 저장소 `SecureStorage`(이슈 #10)다. `HttpTransport`는 이미 이 규칙을 따르며 Kotlin 셸(Ktor)만 있어 콜백 인터페이스를 두지 않는다.
- 관련: ADR-0005, ADR-0006, ADR-0013, ADR-0015, ADR-0016, 이슈 #8·#10, carti-RIBs-Swift #45
