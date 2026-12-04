# 로그인 샘플, 채널 경로

`login-shared`의 RIB 트리(Root → LoggedOut ⇄ LoggedIn → TodoList·TodoDetail)를 wire 채널로 그리는 모듈입니다. iOS·macOS 셸이 Obj-C 헤더 대신 채널로 코어와 말하는 방식을 기존 경로(`samples/ios-login`)와 나란히 비교합니다(ADR-0021).

| 파일 | 역할 |
|---|---|
| `LoginChannelApp` | 셸이 보는 유일한 공개 타입. `onMessage`(코어 → 셸), `send`(셸 → 코어), `start`·`stop` |
| `LoginChannelViews` | login-shared 뷰 계약을 `ChannelView`로 구현(ADR-0026). 모두 `internal` |
| `LoginChannelContract` | 셸과 주고받는 상태·액션 wire 타입과 스키마. login-shared의 뷰 상태와 따로 둔다 |

## 화면과 슬롯

| 계약 | 슬롯 | 액션(`kind`) |
|---|---|---|
| `Root` | `content` | `backPressed` |
| `LoggedOut` | | `loginTapped(rawName)` |
| `LoggedIn` | `list`, `detail` | `logoutTapped` |
| `TodoList` | | `todoTapped(id)` |
| `TodoDetail` | | `toggleDoneTapped`, `backTapped` |

상세는 `detail` 슬롯에 열리고, 목록 위에 겹칠지는 셸 뷰가 정합니다.

## 실행

```bash
./gradlew :samples:login-channel:allTests            # 채널 메시지만으로 로그인·목록·상세·뒤로·로그아웃
./gradlew :samples:login-channel:generateLoginSchema # build/schema/LoginChannel.json (Swift 셸 코드 생성 입력)
```

## 알려진 한계

- `LoggedOut` 인터랙터는 첫 `render`를 하지 않으므로, 채널 뷰가 만들어질 때 기본 상태를 먼저 보낸다. 셸은 첫 `render` 전에는 화면을 그리지 않는다.
- 로그아웃하면 `LoggedIn`은 닫히지만 그 아래 `TodoList`·`TodoDetail` 화면은 내려가기만 하고 채널 등록이 남는다(라우터가 자식 뷰를 숨기지 않고 트리째 떼기 때문). 로그인 한 번에 화면 둘이다.
