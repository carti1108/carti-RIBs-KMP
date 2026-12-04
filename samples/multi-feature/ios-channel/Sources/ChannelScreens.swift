import RIBsKMPChannel
import SwiftUI

// 채널 화면 어댑터. 스토어에서 생성 타입으로 상태를 읽어 순수 뷰에 값으로 넘기고, 입력을 생성 액션으로 보낸다(ADR-0011, ADR-0027).

/// 맨 위 `Root` 화면. `overlay`(설정)가 있으면 그것을, 없으면 `main`(로그인·가입·할 일)을 보인다.
struct RootChannelScreen: View {
    let store: ChannelStore

    var body: some View {
        if let root = store.roots.first,
           let child = store.child(of: root, slot: "overlay") ?? store.child(of: root, slot: "main") {
            ChannelScreenView(store: store, id: child)
        }
    }
}

/// 화면 id 하나를 계약에 맞는 어댑터로 그린다. 첫 `render` 전이면 아무것도 그리지 않는다.
struct ChannelScreenView: View {
    let store: ChannelStore
    let id: String

    var body: some View {
        switch store.screens[id]?.feature {
        case "Login":
            if let state = try? store.state(of: id, as: LoginViewState.self) {
                LoginView(
                    errorMessage: state.errorMessage,
                    onLogin: { store.send(LoginViewAction.loginTapped(rawName: $0), to: id) },
                    onSignup: { store.send(LoginViewAction.signupTapped, to: id) }
                )
            }
        case "Signup":
            if let state = try? store.state(of: id, as: SignupViewState.self) {
                SignupView(
                    errorMessage: state.errorMessage,
                    onSignup: { store.send(SignupViewAction.signupTapped(rawName: $0), to: id) },
                    onCancel: { store.send(SignupViewAction.cancelTapped, to: id) }
                )
            }
        case "Todo":
            if let state = try? store.state(of: id, as: TodoViewState.self) {
                TodoView(
                    userName: state.userName,
                    rows: state.items.map { TodoRow(id: $0.id, title: $0.title, isDone: $0.isDone) },
                    isLoading: state.isLoading,
                    errorMessage: state.errorMessage,
                    onToggle: { store.send(TodoViewAction.toggleTapped(id: $0), to: id) },
                    onRetry: { store.send(TodoViewAction.retryTapped, to: id) },
                    onSettings: { store.send(TodoViewAction.settingsTapped, to: id) }
                )
            }
        case "Settings":
            if let state = try? store.state(of: id, as: SettingsViewState.self) {
                SettingsView(
                    userName: state.userName,
                    onLogout: { store.send(SettingsViewAction.logoutTapped, to: id) },
                    onClose: { store.send(SettingsViewAction.closeTapped, to: id) }
                )
            }
        default:
            EmptyView()
        }
    }
}
