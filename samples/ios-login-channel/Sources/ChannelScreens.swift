import RIBsKMPChannel
import SwiftUI

// 채널 화면 어댑터. 스토어에서 생성 타입으로 상태를 읽어 순수 뷰(ios-login과 같은 파일)에 값으로 넘기고,
// 사용자 입력을 생성 액션으로 보낸다. KotlinArray·Int32 캐스팅·@ObjCName 없이 Swift 타입만 쓴다(ADR-0021 조건 2).

/// 맨 위 `Root` 화면의 `content` 슬롯에 놓인 화면을 그린다.
struct RootChannelScreen: View {
    let store: ChannelStore

    var body: some View {
        if let root = store.roots.first, let child = store.child(of: root, slot: "content") {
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
        case "LoggedOut":
            if let state = try? store.state(of: id, as: LoggedOutViewState.self) {
                LoggedOutView(errorMessage: state.errorMessage, isLoading: state.isLoading) { name in
                    store.send(LoggedOutViewAction.loginTapped(rawName: name), to: id)
                }
            }
        case "LoggedIn":
            if let state = try? store.state(of: id, as: LoggedInViewState.self) {
                LoggedInView(
                    userName: state.userName,
                    sessionSeconds: state.sessionSeconds,
                    onLogout: { store.send(LoggedInViewAction.logoutTapped, to: id) }
                ) {
                    // 상세가 열려 있으면 목록 대신 상세를 보인다(ios-login의 슬롯과 같은 모습).
                    if let child = store.child(of: id, slot: "detail") ?? store.child(of: id, slot: "list") {
                        AnyView(ChannelScreenView(store: store, id: child))
                    }
                }
            }
        case "TodoList":
            if let state = try? store.state(of: id, as: TodoListViewState.self) {
                TodoListView(rows: state.todos.map { TodoRow(id: $0.id, title: $0.title, isDone: $0.isDone) }) { todoId in
                    store.send(TodoListViewAction.todoTapped(id: todoId), to: id)
                }
            }
        case "TodoDetail":
            if let state = try? store.state(of: id, as: TodoDetailViewState.self) {
                TodoDetailView(
                    title: state.title,
                    isDone: state.isDone,
                    onBack: { store.send(TodoDetailViewAction.backTapped, to: id) },
                    onToggleDone: { store.send(TodoDetailViewAction.toggleDoneTapped, to: id) }
                )
            }
        default:
            EmptyView()
        }
    }
}
