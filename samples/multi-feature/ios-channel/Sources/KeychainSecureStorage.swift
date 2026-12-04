import Foundation
import Security

/// iOS 셸의 보안 저장소 셸 기능(ADR-0017, ADR-0023). 값은 Keychain generic password로 둔다.
///
/// 생성 프로토콜 `SecureStorageShell`을 구현한다. 사용자나 OS가 막으면 선언한 오류 `SecureStorageError.denied`를 던지고(`failure`),
/// 그 밖의 Keychain 실패는 `KeychainFailure`를 던져 `transport`로 간다.
/// Keychain 호출은 메인 스레드를 막지 않도록 직렬 큐에서 받은 순서대로 돈다.
@MainActor
final class KeychainSecureStorage: SecureStorageShell {
    private let service: String
    private let queue = DispatchQueue(label: "com.carti.ribs.samples.secure-storage")

    init(service: String = KeychainSecureStorage.defaultService) {
        self.service = service
    }

    nonisolated static let defaultService = "\(Bundle.main.bundleIdentifier ?? "com.carti.ribs.samples.multi").secure-storage"

    func read(key: String) async throws -> String? {
        let service = service
        return try await run { () throws -> String? in
            var search = Self.baseQuery(service: service, key: key)
            search[kSecReturnData as String] = true
            search[kSecMatchLimit as String] = kSecMatchLimitOne
            var item: CFTypeRef?
            let status = SecItemCopyMatching(search as CFDictionary, &item)
            switch status {
            case errSecSuccess:
                guard let data = item as? Data, let value = String(data: data, encoding: .utf8) else {
                    throw KeychainFailure(message: "Keychain item is not UTF-8 text")
                }
                return value
            case errSecItemNotFound:
                return nil
            default:
                throw Self.failure(status, operation: "SecItemCopyMatching")
            }
        }
    }

    func write(key: String, value: String) async throws {
        let service = service
        try await run {
            let query = Self.baseQuery(service: service, key: key)
            let attributes: [String: Any] = [kSecValueData as String: Data(value.utf8)]
            var status = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
            if status == errSecItemNotFound {
                var item = query
                item[kSecValueData as String] = Data(value.utf8)
                item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
                status = SecItemAdd(item as CFDictionary, nil)
            }
            guard status == errSecSuccess else { throw Self.failure(status, operation: "SecItemUpdate/SecItemAdd") }
        }
    }

    func delete(key: String) async throws {
        let service = service
        try await run {
            let status = SecItemDelete(Self.baseQuery(service: service, key: key) as CFDictionary)
            // 없는 키를 지워도 성공이다.
            guard status == errSecSuccess || status == errSecItemNotFound else { throw Self.failure(status, operation: "SecItemDelete") }
        }
    }

    /// 직렬 큐에서 돌리고 결과를 기다린다. 받은 순서대로 처리하므로 저장 직후 삭제하면 삭제가 나중에 적용된다.
    private func run<T: Sendable>(_ work: @escaping @Sendable () throws -> T) async throws -> T {
        try await withCheckedThrowingContinuation { continuation in
            queue.async {
                continuation.resume(with: Result { try work() })
            }
        }
    }

    nonisolated private static func baseQuery(service: String, key: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
    }

    /// 사용자나 OS가 접근을 막은 경우(기기 잠김, 생체 인증 취소·실패)는 선언한 오류, 그 밖은 전송 오류다.
    nonisolated private static func failure(_ status: OSStatus, operation: String) -> any Error {
        if status == errSecInteractionNotAllowed || status == errSecUserCanceled || status == errSecAuthFailed {
            return SecureStorageError.denied
        }
        let message = SecCopyErrorMessageString(status, nil) as String? ?? "unknown"
        return KeychainFailure(message: "\(operation) failed: \(message) (\(status))")
    }
}

/// Keychain이 결과를 만들지 못했다. 셸 기능 응답의 `transport` 메시지가 된다.
struct KeychainFailure: Error, CustomStringConvertible {
    let message: String
    var description: String { message }
}
