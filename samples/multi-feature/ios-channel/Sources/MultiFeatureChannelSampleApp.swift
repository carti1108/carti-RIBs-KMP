import MultiFeatureChannel
import RIBsKMPChannel
import SwiftUI

@main
struct MultiFeatureChannelSampleApp: App {
    @State private var host = ChannelHost()

    var body: some Scene {
        WindowGroup {
            RootChannelScreen(store: host.store)
                .onAppear { host.start() }
        }
    }
}

/// Kotlin 코어(`MultiFeatureChannelApp`)와 셸 스토어(`ChannelStore`)를 문자열 메시지로 잇는다(ADR-0021).
/// 셸 기능 요청은 생성 라우터(`ChannelContractShell`)가 Keychain 구현으로 넘긴다(ADR-0023).
@MainActor
final class ChannelHost {
    let store: ChannelStore
    private let link: ChannelLink
    private let shell = ChannelContractShell()
    private var isStarted = false

    init() {
        let link = ChannelLink()
        self.link = link
        store = ChannelStore(features: ChannelContract.features) { message in link.toCore(message) }
        shell.secureStorage = KeychainSecureStorage()
        store.shell = shell
        link.store = store
        // 실행 인자 `-todoBaseURL http://127.0.0.1:<포트>/api`를 주면 실제 서버로 요청한다. 없으면 샘플 서버를 쓴다.
        let todoBaseURL = UserDefaults.standard.string(forKey: "todoBaseURL")
        link.core = MultiFeatureChannelApp(todoBaseUrl: todoBaseURL) { message in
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
    var core: MultiFeatureChannelApp?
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
