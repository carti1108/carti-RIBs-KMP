import LoginChannel
import RIBsKMPChannel
import SwiftUI

@main
struct LoginChannelSampleApp: App {
    @State private var host = ChannelHost()

    var body: some Scene {
        WindowGroup {
            RootChannelScreen(store: host.store)
                .onAppear { host.start() }
        }
    }
}

/// Kotlin 코어(`LoginChannelApp`)와 셸 스토어(`ChannelStore`)를 문자열 메시지로 잇는다(ADR-0021).
/// 경계를 건너는 것은 `send(message:)`와 `onMessage` 두 개뿐이다. 두 방향 모두 메인 스레드에서 오간다.
@MainActor
final class ChannelHost {
    let store: ChannelStore
    private let link: ChannelLink
    private var isStarted = false

    /// 샘플 로그인 지연. 로딩 표시를 눈으로 볼 수 있을 만큼만 둔다. 이름을 `fail`로 넣으면 실패한다.
    private static let loginDelayMillis: Int64 = 800

    init() {
        let link = ChannelLink()
        self.link = link
        store = ChannelStore(features: ChannelContract.features) { message in link.toCore(message) }
        link.store = store
        link.core = LoginChannelApp(authDelayMillis: Self.loginDelayMillis) { message in
            // 코어는 메인 스레드에서만 보낸다(ADR-0005).
            MainActor.assumeIsolated { link.toShell(message) }
        }
    }

    func start() {
        guard !isStarted else { return }
        isStarted = true
        link.core?.start()
    }
}

@MainActor
private final class ChannelLink {
    var core: LoginChannelApp?
    weak var store: ChannelStore?

    func toCore(_ message: String) {
        do {
            try core?.send(message: message)
        } catch {
            assertionFailure("core rejected \(message): \(error)")
        }
    }

    func toShell(_ message: String) {
        do {
            try store?.receive(message)
        } catch {
            assertionFailure("shell rejected \(message): \(error)")
        }
    }
}
