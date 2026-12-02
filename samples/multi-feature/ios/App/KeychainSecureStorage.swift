import AppShared
import Foundation
import os
import Security

/// iOS 셸의 보안 저장소 셸 기능(ADR-0017). 값은 Keychain generic password로 둔다.
///
/// 공유 코드의 `CallbackSecureStorage`를 구현한다. Swift 경계에 suspend를 두지 않으려고 결과는 응답 객체로 알린다(ADR-0006).
/// Keychain 호출은 메인 스레드를 막지 않도록 직렬 큐에서 받은 순서대로 돈다. 응답은 그 큐에서 부른다.
final class KeychainSecureStorage: NSObject, CallbackSecureStorage, @unchecked Sendable {
    // @unchecked Sendable: 저장 프로퍼티는 불변이고, Keychain 접근은 모두 `queue`에서 한다.
    private let service: String
    private let queue = DispatchQueue(label: "com.carti.ribs.samples.secure-storage")

    init(service: String = KeychainSecureStorage.defaultService) {
        self.service = service
    }

    func read(key: String, reply: any SecureReadReply) -> any ShellCall {
        submit(reply) { [service] reply in
            var query = Self.baseQuery(service: service, key: key)
            query[kSecReturnData as String] = true
            query[kSecMatchLimit as String] = kSecMatchLimitOne
            var item: CFTypeRef?
            let status = SecItemCopyMatching(query as CFDictionary, &item)
            switch status {
            case errSecSuccess:
                guard let data = item as? Data, let value = String(data: data, encoding: .utf8) else {
                    reply.transportFailed(message: "Keychain item is not UTF-8 text")
                    return
                }
                reply.found(value: value)
            case errSecItemNotFound:
                reply.notFound()
            case _ where Self.isDenied(status):
                reply.denied()
            default:
                reply.transportFailed(message: Self.describe(status, operation: "SecItemCopyMatching"))
            }
        }
    }

    func write(key: String, value: String, reply: any SecureWriteReply) -> any ShellCall {
        submit(reply) { [service] reply in
            let query = Self.baseQuery(service: service, key: key)
            let attributes: [String: Any] = [kSecValueData as String: Data(value.utf8)]
            var status = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
            if status == errSecItemNotFound {
                var item = query
                item[kSecValueData as String] = Data(value.utf8)
                item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
                status = SecItemAdd(item as CFDictionary, nil)
            }
            Self.answerWrite(reply, status: status, operation: "SecItemUpdate/SecItemAdd")
        }
    }

    func delete(key: String, reply: any SecureWriteReply) -> any ShellCall {
        submit(reply) { [service] reply in
            let status = SecItemDelete(Self.baseQuery(service: service, key: key) as CFDictionary)
            // 없는 키를 지워도 성공이다.
            Self.answerWrite(reply, status: status == errSecItemNotFound ? errSecSuccess : status, operation: "SecItemDelete")
        }
    }

    /// 이 서비스의 항목을 모두 지운다. UI 테스트가 실행 인자 `-resetSavedSession YES`로 부른다.
    static func removeAll(service: String = defaultService) {
        let query: [String: Any] = [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service]
        SecItemDelete(query as CFDictionary)
    }

    static let defaultService = "\(Bundle.main.bundleIdentifier ?? "com.carti.ribs.samples.multi").secure-storage"

    /// 취소된 호출은 큐에서 차례가 와도 Keychain을 건드리지 않는다. 이미 돌고 있는 Keychain 호출은 멈출 수 없다.
    private func submit<Reply>(_ reply: Reply, _ work: @escaping @Sendable (Reply) -> Void) -> any ShellCall {
        let call = KeychainCall()
        let box = UncheckedBox(reply)
        queue.async {
            guard !call.isCancelled else { return }
            work(box.value)
        }
        return call
    }

    private static func baseQuery(service: String, key: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
    }

    private static func answerWrite(_ reply: any SecureWriteReply, status: OSStatus, operation: String) {
        if status == errSecSuccess {
            reply.done()
        } else if isDenied(status) {
            reply.denied()
        } else {
            reply.transportFailed(message: describe(status, operation: operation))
        }
    }

    /// 사용자나 OS가 접근을 막은 경우. 기기 잠김, 생체 인증 취소·실패.
    private static func isDenied(_ status: OSStatus) -> Bool {
        status == errSecInteractionNotAllowed || status == errSecUserCanceled || status == errSecAuthFailed
    }

    private static func describe(_ status: OSStatus, operation: String) -> String {
        let message = SecCopyErrorMessageString(status, nil) as String? ?? "unknown"
        return "\(operation) failed: \(message) (\(status))"
    }
}

/// `ShellCall` 구현. 공유 코드가 아무 스레드에서나 `cancel()`을 부를 수 있어 잠금으로 지킨다.
private final class KeychainCall: NSObject, ShellCall, Sendable {
    private let cancelled = OSAllocatedUnfairLock(initialState: false)

    var isCancelled: Bool { cancelled.withLock { $0 } }

    func cancel() {
        cancelled.withLock { $0 = true }
    }
}

/// 공유 코드의 응답 객체는 Sendable이 아니지만 아무 스레드에서나 불러도 된다(`CallbackSecureStorage` 계약).
private struct UncheckedBox<Value>: @unchecked Sendable {
    let value: Value
    init(_ value: Value) { self.value = value }
}
