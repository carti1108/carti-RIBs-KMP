### ADR-0018 셸 기능 테스트는 범용 기록기 `ShellCallRecorder`와 기능별 기록용 가짜로 한다
- 상태: 채택
- 날짜: 2026-12-02
- 배경:
  - ADR-0017 이후 셸 기능을 부르는 코드를 테스트할 때마다 가짜 구현을 손으로 쓴다(`SavedSessionTest`의 `FakeSecureStorage`, todo-data의 `HttpTransport` 가짜들). 가짜마다 대기(`CompletableDeferred`), 취소 기록, 호출 순서 기록을 따로 구현한다.
  - Crux 코어 테스트처럼 "이 동작이면 이 요청이 나가고, 이 응답이면 이 상태가 된다"를 짧게 쓰고 싶다(이슈 #13, carti-RIBs-Swift #53).
  - Swift 쪽은 생성기가 셸 기능마다 기록기를 만든다. 이 레포에는 생성기가 없다.
  - 플랫폼 전용 목 도구(Mockito, MockK)는 쓰지 않는다(AGENTS.md).
- 결정:
  - 새 라이브러리 모듈 `ribs-testing`(commonMain, `explicitApi`, ABI 덤프)에 범용 기록기를 둔다. 테스트 소스에서만 의존한다.
  - `ShellRequest<R>`: 셸 기능 호출 하나를 나타내는 요청 객체. `R`은 결과 타입이다.
  - `ShellCallRecorder`:
    - `await(request)`: 기록용 가짜가 부른다. 테스트가 답할 때까지 멈춘다.
    - `next<T>()`: 아직 꺼내지 않은 가장 오래된 요청을 꺼낸다. 타입이 다르거나 요청이 없으면 `AssertionError`.
    - `requests`: 받은 모든 요청(순서 확인용).
    - `assertNoPending()`: 응답도 취소도 안 된 요청이 남으면 `AssertionError`. 테스트가 직접 부른다.
  - `PendingShellCall`: `respond(result)`(결과 타입은 요청 타입이 정함), `fail(error)`(전송 오류), `isCancelled`. 응답은 한 번만, 취소된 뒤에는 할 수 없다(`IllegalStateException`).
  - 요청 클래스에는 타입 매개변수를 두지 않는다. `next<T>()`는 실행 시점에 클래스만 비교해 `Get<Int>`와 `Get<String>`을 구분하지 못한다.
  - 기능마다 기록용 가짜를 손으로 쓴다. 메서드 하나가 한 줄(`recorder.await(Read(key))`)이다. 생성기가 생기면 이 부분만 만든다.
  - 시간 초과는 `Clock` 셸 기능 없이 `runTest` 가상 시간으로 재현한다. 코어의 `withTimeout`이 테스트 디스패처의 가상 시간을 따른다(`ShellCallRecorderTest.callerTimeoutUsesVirtualTimeAndCancelsRequest`).
- 고려했던 대안:
  (1) 기능마다 기록기 전체를 손으로 쓰기: 타입이 가장 구체적이다. 대신 대기·취소·남은 요청 확인이 기능마다 반복된다. 기각.
  (2) `ribs-core`에 넣기: 모듈이 하나 줄어든다. 대신 테스트 전용 API가 앱 코드의 공개 API와 xcframework에 섞인다. 기각.
  (3) 테스트가 끝날 때 남은 요청을 자동으로 실패시키기: 빠뜨리지 않는다. 대신 kotlin.test 공통 코드에는 `@AfterTest`뿐이라 `runTest`를 감싸는 헬퍼가 더 필요하다. 명시적 호출로 둔다. 기각.
  (4) 응답을 미리 등록해 두기(스텁 방식): 테스트가 짧다. 대신 "요청이 나간 뒤 응답 전 상태"(로딩 표시, 화면 없음)와 취소를 확인할 수 없다. 기각.
  (5) `Clock` 셸 기능 두기(carti-RIBs-Swift #53): 시간을 테스트가 직접 진행한다. 코루틴 테스트 디스패처가 이미 가상 시간을 주므로 필요 없다. 시간 값 자체(현재 시각)가 필요한 기능이 생기면 그때 셸 기능으로 둔다. 보류.
- 결과:
  - 기록기 테스트 11개(응답, 실패, 순서, 잘못된 타입, 요청 없음, 모두 꺼낸 뒤 다시 꺼내기, 남은 요청, 취소, 꺼낸·안 꺼낸 요청 취소 뒤 순서, 중복 응답, 시간 초과)를 JVM·JS에서 확인했다. Kotlin/Native 테스트는 CI에서도 돌리지 않는다(`ios.yml`은 프레임워크 빌드와 XCUITest만 한다).
  - CI `check` 잡이 `:ribs-testing:check`(ABI 검사 포함)를 함께 돌린다.
  - 응답을 넣은 뒤 호출한 쪽이 재개되기 전에 취소되면 `isCancelled`는 false로 남는다.
  - "테스트 소스에서만 의존한다"는 빌드가 막지 않는다. 리뷰로 지킨다.
  - 응답하지 않을 요청을 띄우는 테스트는 `backgroundScope`를 써야 `runTest`가 끝난다.
  - JVM 코루틴은 예외를 복사해 다시 던지므로 `fail`로 넣은 예외는 같은 객체가 아니라 타입·메시지로 비교한다.
  - 기록기는 한 스레드(테스트 디스패처)에서만 쓴다. 내부에 락이 없다.
- 관련: ADR-0005, ADR-0017, 이슈 #13, carti-RIBs-Swift #53
