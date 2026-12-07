### ADR-0029 multi-feature 샘플을 화면 µFeature와 `core/{domain,data,infrastructure,testing}/<영역>` 계층 모듈로 나눈다
- 상태: 제안
- 날짜: 2026-12-07
- 배경:
  - 지금 `samples/multi-feature`의 모듈은 이렇다.
    - 화면: login, signup, settings, todo가 `<화면>-api`·`<화면>-impl` 두 모듈씩. `-api`는 뷰 계약을 wire 타입으로 쓰므로 kotlinx.serialization을 쓴다(ADR-0027).
    - `data/todo-data`: `HttpTransport`(`ShellProvided`), `KtorHttpTransport`, `BearerTokenTransport`, `ProblemDetails`, `TodoApiClient`, `TodoDto`, `RemoteTodoRepository`, `SampleTodoServer` (ADR-0012~0015).
    - `data/secure-storage`: `SecureStorage`(`ShellProvided`, ADR-0017). `data/secure-storage-channel`: iOS 채널 구현(ADR-0023).
    - `app-root`: 조립, `SavedSession`(로그인 이름 저장·복원).
  - 클린 아키텍처 계층이 모듈로 드러나지 않는다.
    - `TodoRepository`·`TodoRepositoryException`·`TodoItem`이 `todo-api`에 있다. `TodoItem`은 Entity, 화면 상태, wire 타입을 겸한다.
    - `todo-data`에 HTTP 공용 부품(전송, 토큰, 오류 본문)과 할 일 API 해석, 저장소 구현이 섞여 있다. `todo-data`가 `todo-api`(화면 모듈)에 의존한다.
    - 이름 검증(`trim()` 후 비면 오류)이 `LoginInteractor`와 `SignupInteractor`에 똑같이 있다. 로그인 이름은 `RootInteractor.userName`이 들고 `TodoBuildable`·`SettingsBuildable`에 인자로 넘긴다. 세션 저장은 `app-root`의 `SavedSession`이 한다.
    - 할 일 토글과 파일에서 추가는 `TodoInteractor`가 자기 목록만 바꾼다. UseCase가 없다.
    - Testing 모듈이 없고, 테스트는 `todo-data`·`app-root`·`export/ios-channel`의 `commonTest`에 있다.
  - carti-RIBs-Swift는 같은 역할의 샘플을 이 구조로 나눴다(Swift ADR-0049, carti1108/carti-RIBs-Swift#80). 두 코어를 같은 앱 구조에서 비교하려면 KMP 샘플도 같은 모양이어야 한다(이슈 #57). 기준 구조는 carti-marketplace `apple-dev:microfeature-clean-architecture` 스킬이다.
- 결정:
  1. **영역은 셋이다.** `feature/`는 Presentation 계층으로 화면 하나가 µFeature 하나다. `core/`는 Presentation을 뺀 클린 아키텍처 계층이다. `app-root`는 조립 모듈 하나다. `data/` 폴더는 없앤다.
  2. **화면 µFeature는 다섯 단위다.** Gradle 모듈 이름은 지금 관례를 유지한다.

     | 역할 | 자리 |
     |---|---|
     | Interface | `feature/<화면>-api` |
     | Impl | `feature/<화면>-impl` |
     | Testing | `feature/<화면>-testing` (새 모듈. 자기 `-api` 계약의 대역만) |
     | Tests | `feature/<화면>-impl`의 `commonTest` 소스셋 |
     | Example | 플랫폼 쪽. Android는 화면별 데모 모듈, iOS는 화면별 Example 타깃, Web은 화면별 진입점 |

     Tests는 아무도 의존하지 않으므로 모듈 대신 소스셋으로 둔다. JVM·JS 양쪽에서 돈다.
  3. **업무 영역은 Auth와 Todo 둘이다.** login·signup은 Auth를 쓰는 화면이다. settings는 자기 영역 없이 Auth의 현재 사용자 관찰·로그아웃 UseCase를 쓴다. 기술 Infrastructure는 지금 있는 셸 기능 단위로 둔다.

     ```
     core/
     ├── domain/          auth-domain, todo-domain
     ├── data/            auth-data, todo-data
     ├── infrastructure/  auth-infrastructure, todo-infrastructure,
     │                    network-infrastructure, secure-storage-infrastructure,
     │                    secure-storage-channel-infrastructure
     └── testing/         auth-testing, todo-testing, network-testing
     ```

     모듈 이름은 `<영역>-<계층>`이다. 계층이 접미어라서 경계 검사를 이름으로 한다.
  4. **의존 규칙.** Gradle 의존 선언(`project(...)`)으로 검사한다.
     - `feature/*-api`·`*-impl` → `ribs-core`, 쓰는 영역의 `*-domain`, 자식 화면 `*-api`. `*-data`·`*-infrastructure`에 의존하지 않는다.
     - `*-domain` → 다른 `*-domain` 한 방향만, 순환 금지.
     - `*-data` → 자기 영역 `*-domain`만. DataSource 인터페이스와 DTO를 선언한다.
     - `*-infrastructure`(업무) → 자기 영역 `*-data`·`*-domain`, 기술 Infrastructure. DataSource와 Domain 의존 인터페이스를 구현한다(Infrastructure → Data). 다른 업무 영역의 Data·Infrastructure에 의존하지 않는다.
     - 기술 Infrastructure(`network-`, `secure-storage-`)는 업무 영역을 모른다.
     - `feature/*-impl`의 `commonTest` → `*-testing`과 `ribs-testing`. `*-data`·`*-infrastructure`에 의존하지 않는다.
     - `app-root`만 `*-data`·`*-infrastructure`에 의존한다. 영역 사이 연결(Todo 요청에 인증 토큰 붙이기)도 여기서 한다.
  5. **UseCase는 화면 동작마다 하나다.** Repository 호출을 넘기기만 해도 만든다. 공개 함수는 `execute` 하나다. 인터페이스와 `<이름>UseCaseImpl`은 같은 `*-domain`에 둔다. 화면 Interactor는 UseCase만 받는다.
     - Auth: `SignInUseCase`, `SignUpUseCase`, `SignOutUseCase`, `RestoreSessionUseCase`, `ObserveCurrentUserUseCase`. 이름 검증은 `UserName` Entity 생성에서 한다.
     - Todo: `LoadTodosUseCase`, `ObserveTodosUseCase`, `ToggleTodoUseCase`, `AddTodosUseCase`. 토글과 추가가 지금 서버에 요청하지 않는 동작은 유지한다(캐시만 바꾼다).
  6. **타입 변환은 두 번이다.** DTO → Entity는 `*-data`, Entity → 화면 값은 화면 Interactor가 한다. 중간 Data Model은 두지 않는다.
     - Entity `Todo`를 `todo-domain`에 새로 둔다. `TodoItem`은 화면 값·wire 타입으로 `todo-api`에 남는다.
     - `TodoDto`는 `todo-data`에 두고 `@Serializable`만 붙인다. JSON 문자열을 읽고 쓰는 것(`Json`)은 Infrastructure가 한다.
  7. **외부 라이브러리와 플랫폼 기능은 Infrastructure에서만 쓴다.** Swift의 "Foundation은 Infrastructure에서만"에 해당하는 KMP 규칙이다.
     - `*-domain`: Kotlin 표준 라이브러리와 `kotlinx-coroutines-core`만.
     - `*-data`: 위 + `kotlinx-serialization-core`(DTO 어노테이션)만.
     - `*-infrastructure`: Ktor 클라이언트·엔진, `kotlinx-serialization-json`, `ribs-channel`. Ktor 엔진을 타깃별 의존성으로 고르는 방식(ADR-0013)은 `network-infrastructure`로 그대로 옮긴다.
     - `feature/*-api`가 wire 계약용으로 kotlinx.serialization을 쓰는 것(ADR-0027)은 이 규칙의 예외로 둔다. 화면은 JSON을 직접 읽지 않는다.
     - 플랫폼 기능은 지금처럼 기술 Infrastructure가 `ShellProvided` 인터페이스로 선언하고 플랫폼이 구현한다(ADR-0017). `expect/actual`은 쓰지 않는다.
  8. **도메인 데이터는 Repository 캐시에 두고, 수명은 그 인스턴스를 만든 RIB을 따른다.**
     - 현재 사용자: `AuthRepositoryImpl`이 갖고 세션 저장은 `AuthLocalDataSource`(구현은 `auth-infrastructure`, `SecureStorage` 사용)로 한다. `RootInteractor.userName`, `SavedSession`, Builder의 `userName` 인자를 없앤다. 앱 수명이다.
     - 할 일 목록: `TodoRepositoryImpl`이 갖는다. `app-root`가 Todo를 붙일 때마다 새로 만들고, 로그아웃으로 Todo가 떨어지면 버린다. 화면은 `ObserveTodosUseCase`(`Flow`)로 구독하고, 수집은 활성 구간 `coroutineScope`에서 한다(ADR-0002).
     - 로딩·오류·알림 같은 화면 상태는 각 Interactor, 어떤 화면이 붙었는지는 `RootInteractor`가 갖는다.
  9. **경계 검사는 Gradle 태스크로 한다.** 루트 빌드의 `checkRibsRules` 옆에 모듈 의존 검사를 더해 결정 4·7을 확인하고 `check`에 건다. 모듈 경로 접미어로 판정한다.
  10. **지금 코드의 자리.**

      | 지금 | 새 자리 |
      |---|---|
      | `TodoRepository`, `TodoRepositoryException` (`todo-api`) | `todo-domain`의 `TodoRepository`, `TodoError` + 결정 5의 UseCase |
      | `TodoItem` | `todo-api`에 화면 값으로 유지. Entity `Todo`는 `todo-domain` |
      | `RemoteTodoRepository` | `todo-data`의 `TodoRepositoryImpl` |
      | `TodoApiClient`, `TodoApiException` | `todo-infrastructure`의 `TodoRemoteDataSourceImpl`. `TodoRemoteDataSource` 인터페이스와 `TodoDto`는 `todo-data` |
      | `SampleTodoServer` | `todo-infrastructure` |
      | `HttpTransport`, `HttpRequest`, `KtorHttpTransport`, `BearerTokenTransport`, `ProblemDetails` | `network-infrastructure`. 토큰은 `TokenProvider` 인터페이스로 받는다 |
      | `data/secure-storage`, `data/secure-storage-channel` | `secure-storage-infrastructure`, `secure-storage-channel-infrastructure` (코드는 그대로) |
      | `SavedSession` (`app-root`) | `auth-data`의 `AuthRepositoryImpl` + `AuthLocalDataSource`, 구현은 `auth-infrastructure` |
      | Login·Signup의 이름 검증 | `auth-domain`의 `UserName`, `SignInUseCase`, `SignUpUseCase` |
      | `TodoInteractor`의 목록·토글·추가 | `TodoRepositoryImpl` 캐시 + `ToggleTodoUseCase`, `AddTodosUseCase` |
      | `todo-data`의 테스트 | 옮긴 코드를 따라 각 모듈의 `commonTest`. `KtorHttpTransportJvmTest`·`CrossOriginApiBrowserTest`는 `network-infrastructure` |
      | `app-root`·`export/ios-channel`의 흐름 테스트 | 그대로. 실제 구현을 이어 붙인 통합 테스트 역할 |

- 고려했던 대안:
  (1) **현상 유지**: 모듈이 가장 적다. 대신 Swift 샘플과 구조가 달라 비교할 수 없고, `todo-data`가 화면 모듈에 의존하는 방향 문제가 남는다. 기각.
  (2) **화면 모듈 이름을 스킬 이름(`feature-login-interface`)으로 바꾸기**: Swift와 이름까지 맞는다. 대신 export·생성 Swift 타입·문서를 모두 고쳐야 하고 역할 대응은 결정 2의 표로 충분하다. 기각.
  (3) **Tests를 별도 모듈로 두기**: Swift와 단위가 같아진다. 대신 KMP에서는 모듈마다 타깃 설정이 반복되고, `commonTest` 소스셋이 그 역할을 이미 한다. 기각.
  (4) **login·signup·settings를 각자 영역으로 두기**: 화면과 영역이 1:1이 된다. 대신 셋은 같은 사용자 Entity와 이름 규칙을 써서 Entity를 복제하거나 영역끼리 의존해야 한다. 기각.
  (5) **Core를 영역 먼저 나누기(`core/todo/{domain,data,infrastructure}`)**: 영역이 한 폴더에 모인다. 대신 network·secure-storage처럼 업무 없는 부품도 영역처럼 다뤄야 하고 Swift 구조와 어긋난다. 기각.
  (6) **`todo-data`를 그대로 두고 Domain만 빼기**: 이동이 적다. 대신 Data가 Ktor·JSON에 묶이고 HTTP 공용 부품이 할 일 영역에 갇혀 Auth가 쓸 수 없다. Data → Infrastructure 방향을 DataSource 인터페이스로 뒤집는 쪽을 택했다.
  (7) **얇은 동작은 UseCase 생략**: 코드가 준다. 대신 "화면은 UseCase만 안다"에 예외가 생긴다. Swift ADR-0049와 같은 이유로 기각.
  (8) **DTO에서 JSON 해석까지 Data가 하기**: Swift가 DTO에 `Decodable`을 붙이는 것과 비슷하다. 대신 Data가 `kotlinx-serialization-json`에 묶인다. 어노테이션만 Data에 두고 문자열 해석은 Infrastructure에 두어, Swift의 "Foundation은 Infrastructure에서만"과 같은 선을 긋는다.
  (9) **경계를 import 문 스크립트로 검사하기(Swift 방식)**: 방식이 같아진다. 대신 Gradle은 모듈 의존을 선언으로 갖고 있어 선언만 보면 되고, 레포 규칙상 일회성 스크립트보다 빌드 태스크가 맞다. 기각.
  (10) **로그인 이름을 부모 RIB이 들고 Builder 인자로 넘기기(지금 방식)**: RIB 방식 그대로다. 대신 세션 저장소와 부모 필드 두 곳이 진실의 원천이 된다. 기각.
- 결과:
  - 화면은 Domain만 보고 빌드된다. Ktor·JSON·채널을 고쳐도 화면 모듈은 다시 컴파일되지 않는다.
  - 모듈 수가 는다. 지금 화면 8개, data 3개, `app-root`에서, 화면 12개(api·impl·testing × 4), Core 12개(domain 2, data 2, infrastructure 5, testing 3), `app-root`가 된다. 플랫폼 쪽 Example이 화면마다 생긴다.
  - `TodoDependency`·`SettingsDependency`·`LoginDependency`·`SignupDependency`가 UseCase를 요구하고, `TodoBuildable`·`SettingsBuildable`의 `userName` 인자가 빠진다. `MultiFeatureApp` 생성자는 플랫폼 구현(`HttpTransport`, `SecureStorage`)과 서버 주소만 받는다. 공개 API가 바뀌므로 ABI 덤프가 있는 모듈은 같은 커밋에서 갱신한다.
  - 뷰 계약(wire 타입)은 바뀌지 않으므로 생성 Swift 타입(ADR-0025)과 React 뷰는 그대로다. `export/ios-channel`·`export/web-app`·`android-app`은 조립 인자만 고친다.
  - `newRib` 태스크와 `create-rib` 스킬은 화면 모듈만 만든다. `-testing`과 Core 모듈 생성은 후속으로 남긴다.
  - 단일 샘플(`login-shared`, `web-login`, `android-login`, `ios-login`)은 바뀌지 않는다.
  - 채택하면 대체: ADR-0012의 "데이터 계층은 `todo-data` 모듈에 둔다", ADR-0014의 "공유 데이터 계층"이 가리키는 모듈(→ `network-infrastructure`·`todo-infrastructure`). 판단 내용(JSON 라이브러리, 전송·인증·상태 분류의 분담)은 유지한다.
  - 작업 순서(이슈 #57): Core 모듈 → 화면 Interactor 이관 → Testing·Tests → 경계 검사 → 플랫폼 앱·Example.
- 관련: ADR-0002, ADR-0005, ADR-0012, ADR-0013, ADR-0014, ADR-0015, ADR-0017, ADR-0018, ADR-0023, ADR-0025, ADR-0027, ADR-0028, 이슈 #57, carti-RIBs-Swift ADR-0049
