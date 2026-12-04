import LoginChannel
import RIBsKMPChannel
import SwiftUI

@main
struct LoginChannelSampleApp: App {
    @State private var host = ChannelHost()

    var body: some Scene {
        WindowGroup {
            RestoringRootScreen(host: host)
        }
    }
}

/// 장면 저장소(`@SceneStorage`)로 RIB 트리 상태를 복원한다(ADR-0008). 백그라운드로 갈 때 저장하고, 다음 실행의 시작에 넘긴다.
private struct RestoringRootScreen: View {
    let host: ChannelHost
    @SceneStorage("ribState") private var savedState: String?
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        RootChannelScreen(store: host.store)
            .onAppear { host.start(savedState: savedState) }
            .onChange(of: scenePhase) { _, phase in
                if phase == .background { savedState = host.saveState() }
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
        // 코어는 메인 스레드에서만 보낸다(ADR-0005).
        let onMessage: (String) -> Void = { message in MainActor.assumeIsolated { link.toShell(message) } }
        #if DEBUG
        if let todoCount = RenderBenchmark.todoCount {
            do {
                link.core = try LoginChannelApp(authDelayMillis: Self.loginDelayMillis, todoCount: Int32(todoCount), onMessage: onMessage)
                link.benchmark = RenderBenchmark()
                return
            } catch {
                assertionFailure("render benchmark disabled: \(error)")
            }
        }
        #endif
        link.core = LoginChannelApp(authDelayMillis: Self.loginDelayMillis, onMessage: onMessage)
    }

    func start(savedState: String?) {
        guard !isStarted else { return }
        isStarted = true
        link.core?.start(savedState: savedState)
    }

    func saveState() -> String? {
        link.core?.saveState()
    }
}

@MainActor
private final class ChannelLink {
    var core: LoginChannelApp?
    weak var store: ChannelStore?
    #if DEBUG
    var benchmark: RenderBenchmark?
    #endif

    func toCore(_ message: String) {
        #if DEBUG
        if let benchmark {
            return benchmark.measureAction(message) { deliverToCore(message) }
        }
        #endif
        deliverToCore(message)
    }

    func toShell(_ message: String) {
        #if DEBUG
        if let benchmark, let store {
            return benchmark.measureReceive(message, store: store) { deliverToShell(message) }
        }
        #endif
        deliverToShell(message)
    }

    private func deliverToCore(_ message: String) {
        do {
            try core?.send(message: message)
        } catch {
            assertionFailure("core rejected \(message): \(error)")
        }
    }

    private func deliverToShell(_ message: String) {
        do {
            try store?.receive(message)
        } catch {
            assertionFailure("shell rejected \(message): \(error)")
        }
    }
}
