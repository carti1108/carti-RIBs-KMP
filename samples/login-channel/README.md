# 로그인 샘플, 채널 경로

`login-shared`의 RIB 트리(Root → LoggedOut ⇄ LoggedIn → TodoList·TodoDetail)를 wire 채널로 그리는 모듈입니다. iOS·macOS 셸(`samples/ios-login-channel`)이 이 모듈의 `LoginChannel.xcframework`로 코어와 말합니다(ADR-0021).

| 파일 | 역할 |
|---|---|
| `LoginChannelApp` | 셸이 보는 유일한 공개 타입. `onMessage`(코어 → 셸), `send`(셸 → 코어), `start`·`stop` |
| `ChannelRootDependency`(같은 파일) | 모든 뷰를 범용 `StateChannelView`·`SlotChannelView`로 만든다. 화면별 클래스가 없다(ADR-0027) |
| `LoginChannelContract` | 화면 계약 목록과 스키마. 상태·액션은 login-shared 계약 타입을 그대로 쓴다 |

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

## 참고

- 로그아웃하면 `LoggedIn` 뷰가 닫히면서 그 뷰가 보인 `TodoList`·`TodoDetail` 뷰도 함께 닫힌다(ADR-0026, #41).
