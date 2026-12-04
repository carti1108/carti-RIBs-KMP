#if DEBUG
import Foundation
import os
import RIBsKMPChannel

/// ADR-0021 render 실측 장치. Debug 빌드에서 실행 인자 `-renderBenchmarkTodos 100`을 주면 켜진다.
///
/// 상세 화면의 "완료로 표시" 액션 하나를 코어에 보내고 돌아올 때까지(`LoginChannelApp.send`)를 잰다.
/// 그 안에서 코어가 할 일 목록 전체를 인코딩해 보내고, 셸이 받아(`ChannelStore.receive`) 생성 타입으로 디코딩한다.
/// 액션 처리 시간도 들어가므로 render 한 번의 비용보다 크게 나온다(위쪽 경계).
/// 셸 몫(받기 + 디코딩)은 따로 잰다. 결과는 `os.Logger`(서브시스템 `RenderBenchmark`)로 남긴다.
@MainActor
final class RenderBenchmark {
    /// 실행 인자에서 읽은 할 일 개수. 인자가 없으면 nil이고 계측하지 않는다.
    static let todoCount: Int? = {
        let count = UserDefaults.standard.integer(forKey: "renderBenchmarkTodos")
        return count > 0 ? count : nil
    }()

    private static let sampleCount = 20
    private static let logger = Logger(subsystem: "RenderBenchmark", category: "render")

    private var isMeasuring = false
    private var shellDuration: Duration = .zero
    private var listRenders = 0
    private var totals: [Duration] = []
    private var shells: [Duration] = []

    /// 코어로 가는 메시지 하나를 보낸다. 완료 토글 액션이면 왕복 시간을 잰다.
    func measureAction(_ message: String, send: () -> Void) {
        guard message.contains("\"toggleDoneTapped\"") else { return send() }
        isMeasuring = true
        shellDuration = .zero
        listRenders = 0
        let total = ContinuousClock().measure(send)
        isMeasuring = false
        guard listRenders == 1 else {
            Self.logger.error("expected one TodoList render inside the action, got \(self.listRenders)")
            return
        }
        record(total: total, shell: shellDuration)
    }

    /// 셸로 온 메시지 하나를 받는다. 측정 중이면 받기와 할 일 목록 디코딩 시간을 셸 몫에 더한다.
    func measureReceive(_ message: String, store: ChannelStore, receive: () -> Void) {
        guard isMeasuring else { return receive() }
        let isListRender = message.contains("\"todos\"")
        shellDuration += ContinuousClock().measure {
            receive()
            if isListRender, let listId = store.screens.values.first(where: { $0.feature == "TodoList" })?.id {
                _ = try? store.state(of: listId, as: TodoListViewState.self)
            }
        }
        if isListRender { listRenders += 1 }
    }

    private func record(total: Duration, shell: Duration) {
        totals.append(total)
        shells.append(shell)
        Self.logger.info("sample \(self.totals.count): total \(Self.ms(total)) ms, shell \(Self.ms(shell)) ms")
        guard totals.count == Self.sampleCount else { return }
        Self.logger.notice(
            """
            todos \(Self.todoCount ?? 0), n \(Self.sampleCount): \
            total median \(Self.ms(Self.median(self.totals))) max \(Self.ms(self.totals.max() ?? .zero)) ms, \
            shell median \(Self.ms(Self.median(self.shells))) max \(Self.ms(self.shells.max() ?? .zero)) ms
            """
        )
    }

    private static func median(_ values: [Duration]) -> Duration {
        let sorted = values.sorted()
        let mid = sorted.count / 2
        return sorted.count.isMultiple(of: 2) ? (sorted[mid - 1] + sorted[mid]) / 2 : sorted[mid]
    }

    private static func ms(_ duration: Duration) -> String {
        let (seconds, attoseconds) = duration.components
        return String(format: "%.3f", Double(seconds) * 1_000 + Double(attoseconds) / 1e15)
    }
}
#endif
