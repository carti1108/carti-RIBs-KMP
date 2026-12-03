### ADR-0023 채널로 부르는 셸 기능은 wire 성공·오류 타입을 따로 선언하고, 기능마다 어댑터가 ADR-0017 결과로 바꾼다
- 상태: 채택
- 날짜: 2026-12-03
- 배경:
  - carti-RIBs-Swift ADR-0043(#45, PR #63)이 셸 기능 호출을 채널 `request`·`response`로 정했다.
    - 요청 id로 짝을 맞추고, 취소한 호출의 늦은 응답은 버린다. `cancel` op와 코어 타임아웃은 없다.
    - 스키마 JSON에 선택 필드 `shellCapabilities`(함수마다 인자, `returnType`, `errorType`)를 더했다. 스키마 `version`은 3 그대로다.
  - wire와 Swift는 성공 값 `R`과 오류 `E`를 나눈다. `{"kind":"success","value":…}`, `{"kind":"failure","error":{"kind":…}}`, `{"kind":"transport","message":…}`.
  - 이 레포의 셸 기능(ADR-0017)은 결과 sealed 하나에 성공과 실패 case를 함께 두고, 셸이 결과를 만들지 못하면 기능마다 예외를 던진다(`SecureReadResult`, `SecureStorageException`). ADR-0017은 채널을 쓰는 셸이 생기면 콜백 인터페이스를 "채널 어댑터"로 바꾼다고만 적었다.
  - 지금 `WireChannel`은 `response`를 버리고(이슈 #27), `WireSchema`는 `shellCapabilities`를 내지 않는다.
- 결정:
  1. 셸 기능의 wire 모양은 `ShellCapability(name, methods)`와 `ShellMethod(name, args, returns, errors)`로 선언한다.
     - `args`는 인자를 필드로 가진 `data class`이고, 인자가 없으면 `object`다. 필드 이름이 `request.args`의 키다.
     - `returns`는 `success.value`의 타입이다. 반환값이 없으면 `Unit.serializer()`이고, wire에서 `value`가 빠지며 스키마 `returnType`은 `null`이다.
     - `errors`는 sealed여야 한다. 연관값이 없어도 늘 `{"kind": …}` 객체라서 이름 enum(`enum class`)은 받지 않는다.
  2. `WireChannel.call(capability, method, args)`가 셸 기능을 부른다. 동작은 carti-RIBs-Swift ADR-0043과 같다.
     - 요청 id는 `r1`, `r2`… 순서다. 모르는 id와 두 번째 `response`는 버린다.
     - 결과는 `ShellCallResult.Success(R)` 또는 `ShellCallResult.Failure(E)`다.
     - `transport` 결과, 모르는 결과 `kind`, 디코딩할 수 없는 `value`·`error`는 `ShellTransportException`이다.
     - 취소는 `CancellationException`이고 늦은 응답은 버린다. 코어 타임아웃은 두지 않고, ADR-0017대로 호출하는 쪽이 `withTimeout`을 쓴다.
  3. 코어가 보는 셸 기능 인터페이스는 ADR-0017 그대로 둔다. 채널을 쓰는 셸이 있으면 기능마다 채널 어댑터가 그 인터페이스를 구현한다.
     - 어댑터는 `call` 결과를 그 기능의 결과 sealed case로 바꾼다.
     - `ShellTransportException`은 그 기능의 전송 오류 예외로 바꾼다.
     - 어댑터는 생성기가 생기기 전까지 손으로 쓴다.
  4. `WireSchema.build(features, shellCapabilities)`가 `shellCapabilities`를 낸다. 셸 기능이 없으면 필드를 뺀다. 인자에는 `label`을 쓰지 않는다. carti-RIBs-Swift `--schema-in`은 `label`이 없으면 인자 이름을 쓴다.
- 고려했던 대안:
  (1) 코어 인터페이스를 `R`·`E` 분리형(`suspend fun read(key): ShellOutcome<R, E>`)으로 바꾸기: wire와 모양이 같아 어댑터가 필요 없다. 대신 ADR-0017과 `SecureStorage`, 그것을 구현한 Kotlin 셸(Android, 웹)을 모두 바꿔야 한다. 채널을 쓰지 않는 Kotlin 셸도 wire 모양을 따르게 된다. 기각.
  (2) 결과 sealed에서 성공 case 하나에 표시(예: `@WireSuccess`)를 붙이고 나머지 case를 `failure`로 보내기: 선언이 하나로 끝난다. 대신 스키마 `errorType`은 `types`의 이름 있는 enum이어야 해서, 나머지 case로 이름 없는 오류 타입을 지어내야 한다. 성공 case가 둘인 결과(`Found`·`NotFound`)는 나타낼 수 없다. 기각.
  (3) Swift처럼 오류 타입에 `transport`·`cancelled` case를 요구하기(Swift `ShellCallError`): Swift는 typed throws 시그니처를 지키려고 그렇게 했다. Kotlin은 ADR-0017에서 전송 오류를 예외로, 취소를 `CancellationException`으로 정했으므로 오류 타입에 넣지 않는다. wire에는 나가지 않는 차이다.
  (4) `errors`를 생략할 수 있게 하기(던지지 않는 함수): carti-RIBs-Swift `--schema-in`이 `errorType`을 필수로 읽는다. 전송 실패는 어느 함수에나 있으므로 오류 타입이 없는 함수를 두지 않는다. 기각.
- 결과:
  - `ribs-channel` 공개 API에 `ShellCapability`, `ShellMethod`, `ShellCallResult`, `ShellTransportException`, `WireChannel.call`이 더해진다. `ribs-channel`이 `kotlinx-coroutines-core`에 의존한다.
  - Kotlin 코어의 셸 기능도 스키마로 carti-RIBs-Swift 생성기에 넣어 TS·Kotlin 셸 처리 인터페이스를 만들 수 있다. 같은 셸 기능이 두 번 선언된다(ADR-0017 인터페이스와 wire 모양). 어긋나면 어댑터 테스트에서 잡는다.
  - 테스트 계약은 carti-RIBs-Swift `SampleStorage`와 같고, 스키마를 그쪽 스냅숏(`b516f42`)과 비교한다.
- 관련: ADR-0017, ADR-0018, ADR-0019, ADR-0020, ADR-0022, 이슈 #27, carti-RIBs-Swift ADR-0043·#45
