// 자동 생성: ribs-swift-gen, 스키마 version 3. 고치지 말고 스키마에서 다시 만든다.
import Foundation
import RIBsKMPChannel

/// 이 스키마의 계약과 자식 슬롯. `ChannelStore(features: ChannelContract.features, send:)`에 넘긴다.
public enum ChannelContract {
    public static let features: [ChannelFeature] = [
        ChannelFeature(name: "Sample", slots: ["main", "aside"]),
    ]
}

// MARK: - Sample
public struct SampleViewState: Hashable, Sendable {
    public var tiny: Int8
    public var small: Int16
    public var medium: Int
    public var big: Int64
    public var plain: Int
    public var ubyte: UInt8
    public var ushort: UInt16
    public var uint: UInt32
    public var ratio: Float
    public var score: Double
    public var flag: Bool
    public var title: String
    public var createdAt: Foundation.Date
    public var link: Foundation.URL
    public var id: Foundation.UUID
    public var blob: Foundation.Data
    public var tags: [Tag]
    public var labels: Set<String>
    public var counts: [String: Int]
    public var nested: [String: [Tag?]]
    public var optionalLink: Foundation.URL?
    public var priority: Priority
    public var channel: Channel
    public var mood: Mood
    public var badge: Badge
    public var history: [Badge]
    public var huge: UInt64
    public var amount: Foundation.Decimal
    public var byChannel: [Channel: Int]
    public var byPriority: [Priority: String]
    public var byId: [Int64: Tag]

    public init(tiny: Int8, small: Int16, medium: Int, big: Int64, plain: Int, ubyte: UInt8, ushort: UInt16, uint: UInt32, ratio: Float, score: Double, flag: Bool, title: String, createdAt: Foundation.Date, link: Foundation.URL, id: Foundation.UUID, blob: Foundation.Data, tags: [Tag], labels: Set<String>, counts: [String: Int], nested: [String: [Tag?]], optionalLink: Foundation.URL?, priority: Priority, channel: Channel, mood: Mood, badge: Badge, history: [Badge], huge: UInt64, amount: Foundation.Decimal, byChannel: [Channel: Int], byPriority: [Priority: String], byId: [Int64: Tag]) {
        self.tiny = tiny
        self.small = small
        self.medium = medium
        self.big = big
        self.plain = plain
        self.ubyte = ubyte
        self.ushort = ushort
        self.uint = uint
        self.ratio = ratio
        self.score = score
        self.flag = flag
        self.title = title
        self.createdAt = createdAt
        self.link = link
        self.id = id
        self.blob = blob
        self.tags = tags
        self.labels = labels
        self.counts = counts
        self.nested = nested
        self.optionalLink = optionalLink
        self.priority = priority
        self.channel = channel
        self.mood = mood
        self.badge = badge
        self.history = history
        self.huge = huge
        self.amount = amount
        self.byChannel = byChannel
        self.byPriority = byPriority
        self.byId = byId
    }
}

extension SampleViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.tiny = try Wire.decodeInt8(Wire.field(object, "tiny"), path + ".tiny")
        self.small = try Wire.decodeInt16(Wire.field(object, "small"), path + ".small")
        self.medium = try Wire.decodeInt32(Wire.field(object, "medium"), path + ".medium")
        self.big = try Wire.decodeInt64(Wire.field(object, "big"), path + ".big")
        self.plain = try Wire.decodeInt32(Wire.field(object, "plain"), path + ".plain")
        self.ubyte = try Wire.decodeUInt8(Wire.field(object, "ubyte"), path + ".ubyte")
        self.ushort = try Wire.decodeUInt16(Wire.field(object, "ushort"), path + ".ushort")
        self.uint = try Wire.decodeUInt32(Wire.field(object, "uint"), path + ".uint")
        self.ratio = try Wire.decodeFloat32(Wire.field(object, "ratio"), path + ".ratio")
        self.score = try Wire.decodeFloat64(Wire.field(object, "score"), path + ".score")
        self.flag = try Wire.decodeBool(Wire.field(object, "flag"), path + ".flag")
        self.title = try Wire.decodeString(Wire.field(object, "title"), path + ".title")
        self.createdAt = try Wire.decodeTimestamp(Wire.field(object, "createdAt"), path + ".createdAt")
        self.link = try Wire.decodeURL(Wire.field(object, "link"), path + ".link")
        self.id = try Wire.decodeUUID(Wire.field(object, "id"), path + ".id")
        self.blob = try Wire.decodeBytes(Wire.field(object, "blob"), path + ".blob")
        self.tags = try Wire.decodeArray(Wire.field(object, "tags"), path + ".tags") { v, p in try Tag(wire: v, path: p) }
        self.labels = try Wire.decodeSet(Wire.field(object, "labels"), path + ".labels") { v, p in try Wire.decodeString(v, p) }
        self.counts = try Wire.decodeDictionary(Wire.field(object, "counts"), path + ".counts") { v, p in try Wire.decodeInt32(v, p) }
        self.nested = try Wire.decodeDictionary(Wire.field(object, "nested"), path + ".nested") { v, p in try Wire.decodeArray(v, p) { v, p in try Wire.decodeOptional(v, p) { v, p in try Tag(wire: v, path: p) } } }
        self.optionalLink = try Wire.decodeOptional(Wire.field(object, "optionalLink"), path + ".optionalLink") { v, p in try Wire.decodeURL(v, p) }
        self.priority = try Priority(wire: Wire.field(object, "priority"), path: path + ".priority")
        self.channel = try Channel(wire: Wire.field(object, "channel"), path: path + ".channel")
        self.mood = try Mood(wire: Wire.field(object, "mood"), path: path + ".mood")
        self.badge = try Badge(wire: Wire.field(object, "badge"), path: path + ".badge")
        self.history = try Wire.decodeArray(Wire.field(object, "history"), path + ".history") { v, p in try Badge(wire: v, path: p) }
        self.huge = try Wire.decodeUInt64(Wire.field(object, "huge"), path + ".huge")
        self.amount = try Wire.decodeDecimal(Wire.field(object, "amount"), path + ".amount")
        self.byChannel = try Wire.decodeDictionary(Wire.field(object, "byChannel"), path + ".byChannel", key: { k, p in try Channel(wire: .string(k), path: p) }) { v, p in try Wire.decodeInt32(v, p) }
        self.byPriority = try Wire.decodePairs(Wire.field(object, "byPriority"), path + ".byPriority", key: { v, p in try Priority(wire: v, path: p) }) { v, p in try Wire.decodeString(v, p) }
        self.byId = try Wire.decodePairs(Wire.field(object, "byId"), path + ".byId", key: { v, p in try Wire.decodeInt64(v, p) }) { v, p in try Tag(wire: v, path: p) }
    }

    public var wire: WireValue {
        .object([
            "tiny": Wire.encodeInt8(tiny),
            "small": Wire.encodeInt16(small),
            "medium": Wire.encodeInt32(medium),
            "big": Wire.encodeInt64(big),
            "plain": Wire.encodeInt32(plain),
            "ubyte": Wire.encodeUInt8(ubyte),
            "ushort": Wire.encodeUInt16(ushort),
            "uint": Wire.encodeUInt32(uint),
            "ratio": Wire.encodeFloat32(ratio),
            "score": Wire.encodeFloat64(score),
            "flag": Wire.encodeBool(flag),
            "title": Wire.encodeString(title),
            "createdAt": Wire.encodeTimestamp(createdAt),
            "link": Wire.encodeURL(link),
            "id": Wire.encodeUUID(id),
            "blob": Wire.encodeBytes(blob),
            "tags": .array(tags.map { $0.wire }),
            "labels": Wire.encodeSet(labels, order: .natural) { Wire.encodeString($0) },
            "counts": .object(counts.mapValues { Wire.encodeInt32($0) }),
            "nested": .object(nested.mapValues { .array($0.map { Wire.encodeOptional($0) { $0.wire } }) }),
            "optionalLink": Wire.encodeOptional(optionalLink) { Wire.encodeURL($0) },
            "priority": priority.wire,
            "channel": channel.wire,
            "mood": mood.wire,
            "badge": badge.wire,
            "history": .array(history.map { $0.wire }),
            "huge": Wire.encodeUInt64(huge),
            "amount": Wire.encodeDecimal(amount),
            "byChannel": .object(Dictionary(uniqueKeysWithValues: byChannel.map { ($0.key.rawValue, Wire.encodeInt32($0.value)) })),
            "byPriority": Wire.encodePairs(byPriority.map { ($0.key.wire, Wire.encodeString($0.value)) }, order: .natural),
            "byId": Wire.encodePairs(byId.map { (Wire.encodeInt64($0.key), $0.value.wire) }, order: .numericStrings),
        ])
    }
}

public indirect enum SampleViewAction: Hashable, Sendable {
    case refresh
    case pick(id: Foundation.UUID, at: Foundation.Date)
    case setPriority(value: Priority)
    case setChannel(value: Channel)
    case update(tags: [Tag], counts: [String: Int]?)
    case upload(value: Foundation.Data)
    case open(value: Foundation.URL)
    case mark(arg0: Badge, labels: Set<String>)
    case resize(width: UInt16, height: Int8, scale: Float)
    case transfer(amount: Foundation.Decimal, to: Int64)
    case seek(offset: Int)
    case loadPage(value: Page)
    case evaluate(value: Expr)
    case browse(value: Folder)
    case fetched(value: FetchResult)
    case saved(value: SaveResult)
}

extension SampleViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "refresh":
            self = .refresh
        case "pick":
            self = .pick(
                id: try Wire.decodeUUID(Wire.field(object, "id"), path + ".id"),
                at: try Wire.decodeTimestamp(Wire.field(object, "at"), path + ".at")
            )
        case "setPriority":
            self = .setPriority(
                value: try Priority(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "setChannel":
            self = .setChannel(
                value: try Channel(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "update":
            self = .update(
                tags: try Wire.decodeArray(Wire.field(object, "tags"), path + ".tags") { v, p in try Tag(wire: v, path: p) },
                counts: try Wire.decodeOptional(Wire.field(object, "counts"), path + ".counts") { v, p in try Wire.decodeDictionary(v, p) { v, p in try Wire.decodeInt32(v, p) } }
            )
        case "upload":
            self = .upload(
                value: try Wire.decodeBytes(Wire.field(object, "value"), path + ".value")
            )
        case "open":
            self = .open(
                value: try Wire.decodeURL(Wire.field(object, "value"), path + ".value")
            )
        case "mark":
            self = .mark(
                arg0: try Badge(wire: Wire.field(object, "arg0"), path: path + ".arg0"),
                labels: try Wire.decodeSet(Wire.field(object, "labels"), path + ".labels") { v, p in try Wire.decodeString(v, p) }
            )
        case "resize":
            self = .resize(
                width: try Wire.decodeUInt16(Wire.field(object, "width"), path + ".width"),
                height: try Wire.decodeInt8(Wire.field(object, "height"), path + ".height"),
                scale: try Wire.decodeFloat32(Wire.field(object, "scale"), path + ".scale")
            )
        case "transfer":
            self = .transfer(
                amount: try Wire.decodeDecimal(Wire.field(object, "amount"), path + ".amount"),
                to: try Wire.decodeInt64(Wire.field(object, "to"), path + ".to")
            )
        case "seek":
            self = .seek(
                offset: try Wire.decodeInt32(Wire.field(object, "offset"), path + ".offset")
            )
        case "loadPage":
            self = .loadPage(
                value: try Page(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "evaluate":
            self = .evaluate(
                value: try Expr(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "browse":
            self = .browse(
                value: try Folder(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "fetched":
            self = .fetched(
                value: try FetchResult(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "saved":
            self = .saved(
                value: try SaveResult(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .refresh:
            return .object(["kind": .string("refresh")])
        case let .pick(p0, p1):
            return .object([
                "kind": .string("pick"),
                "id": Wire.encodeUUID(p0),
                "at": Wire.encodeTimestamp(p1),
            ])
        case let .setPriority(p0):
            return .object([
                "kind": .string("setPriority"),
                "value": p0.wire,
            ])
        case let .setChannel(p0):
            return .object([
                "kind": .string("setChannel"),
                "value": p0.wire,
            ])
        case let .update(p0, p1):
            return .object([
                "kind": .string("update"),
                "tags": .array(p0.map { $0.wire }),
                "counts": Wire.encodeOptional(p1) { .object($0.mapValues { Wire.encodeInt32($0) }) },
            ])
        case let .upload(p0):
            return .object([
                "kind": .string("upload"),
                "value": Wire.encodeBytes(p0),
            ])
        case let .open(p0):
            return .object([
                "kind": .string("open"),
                "value": Wire.encodeURL(p0),
            ])
        case let .mark(p0, p1):
            return .object([
                "kind": .string("mark"),
                "arg0": p0.wire,
                "labels": Wire.encodeSet(p1, order: .natural) { Wire.encodeString($0) },
            ])
        case let .resize(p0, p1, p2):
            return .object([
                "kind": .string("resize"),
                "width": Wire.encodeUInt16(p0),
                "height": Wire.encodeInt8(p1),
                "scale": Wire.encodeFloat32(p2),
            ])
        case let .transfer(p0, p1):
            return .object([
                "kind": .string("transfer"),
                "amount": Wire.encodeDecimal(p0),
                "to": Wire.encodeInt64(p1),
            ])
        case let .seek(p0):
            return .object([
                "kind": .string("seek"),
                "offset": Wire.encodeInt32(p0),
            ])
        case let .loadPage(p0):
            return .object([
                "kind": .string("loadPage"),
                "value": p0.wire,
            ])
        case let .evaluate(p0):
            return .object([
                "kind": .string("evaluate"),
                "value": p0.wire,
            ])
        case let .browse(p0):
            return .object([
                "kind": .string("browse"),
                "value": p0.wire,
            ])
        case let .fetched(p0):
            return .object([
                "kind": .string("fetched"),
                "value": p0.wire,
            ])
        case let .saved(p0):
            return .object([
                "kind": .string("saved"),
                "value": p0.wire,
            ])
        }
    }
}

public struct Tag: Hashable, Sendable {
    public var name: String
    public var color: UInt8

    public init(name: String, color: UInt8) {
        self.name = name
        self.color = color
    }
}

extension Tag: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.name = try Wire.decodeString(Wire.field(object, "name"), path + ".name")
        self.color = try Wire.decodeUInt8(Wire.field(object, "color"), path + ".color")
    }

    public var wire: WireValue {
        .object([
            "name": Wire.encodeString(name),
            "color": Wire.encodeUInt8(color),
        ])
    }
}

public enum Priority: Int, Hashable, Sendable, CaseIterable {
    case low = 0
    case normal = 5
    case high = 6
}

extension Priority: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let raw = try Wire.decodeInt32(wire, path)
        guard let value = Self(rawValue: raw) else { throw WireDecodingError(path: path, reason: "unknown enum value \(raw)") }
        self = value
    }

    public var wire: WireValue { Wire.encodeInt32(rawValue) }
}

public enum Channel: String, Hashable, Sendable, CaseIterable {
    case email = "email"
    case push = "push_notification"
}

extension Channel: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let raw = try Wire.decodeString(wire, path)
        guard let value = Self(rawValue: raw) else { throw WireDecodingError(path: path, reason: "unknown enum value \(raw)") }
        self = value
    }

    public var wire: WireValue { Wire.encodeString(rawValue) }
}

public enum Mood: String, Hashable, Sendable, CaseIterable {
    case calm = "calm"
    case busy = "busy"
}

extension Mood: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let raw = try Wire.decodeString(wire, path)
        guard let value = Self(rawValue: raw) else { throw WireDecodingError(path: path, reason: "unknown enum value \(raw)") }
        self = value
    }

    public var wire: WireValue { Wire.encodeString(rawValue) }
}

public indirect enum Badge: Hashable, Sendable {
    case none
    case count(value: Int)
    case label(text: String, until: Foundation.Date?)
}

extension Badge: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "none":
            self = .none
        case "count":
            self = .count(
                value: try Wire.decodeInt32(Wire.field(object, "value"), path + ".value")
            )
        case "label":
            self = .label(
                text: try Wire.decodeString(Wire.field(object, "text"), path + ".text"),
                until: try Wire.decodeOptional(Wire.field(object, "until"), path + ".until") { v, p in try Wire.decodeTimestamp(v, p) }
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .none:
            return .object(["kind": .string("none")])
        case let .count(p0):
            return .object([
                "kind": .string("count"),
                "value": Wire.encodeInt32(p0),
            ])
        case let .label(p0, p1):
            return .object([
                "kind": .string("label"),
                "text": Wire.encodeString(p0),
                "until": Wire.encodeOptional(p1) { Wire.encodeTimestamp($0) },
            ])
        }
    }
}

public struct Page: Hashable, Sendable {
    public var items: [Tag]
    public var nextCursor: String?

    public init(items: [Tag], nextCursor: String?) {
        self.items = items
        self.nextCursor = nextCursor
    }
}

extension Page: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.items = try Wire.decodeArray(Wire.field(object, "items"), path + ".items") { v, p in try Tag(wire: v, path: p) }
        self.nextCursor = try Wire.decodeOptional(Wire.field(object, "nextCursor"), path + ".nextCursor") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "items": .array(items.map { $0.wire }),
            "nextCursor": Wire.encodeOptional(nextCursor) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum Expr: Hashable, Sendable {
    case number(value: Int)
    case sum(value: [Expr])
    case negate(value: Expr)
}

extension Expr: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "number":
            self = .number(
                value: try Wire.decodeInt32(Wire.field(object, "value"), path + ".value")
            )
        case "sum":
            self = .sum(
                value: try Wire.decodeArray(Wire.field(object, "value"), path + ".value") { v, p in try Expr(wire: v, path: p) }
            )
        case "negate":
            self = .negate(
                value: try Expr(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .number(p0):
            return .object([
                "kind": .string("number"),
                "value": Wire.encodeInt32(p0),
            ])
        case let .sum(p0):
            return .object([
                "kind": .string("sum"),
                "value": .array(p0.map { $0.wire }),
            ])
        case let .negate(p0):
            return .object([
                "kind": .string("negate"),
                "value": p0.wire,
            ])
        }
    }
}

public struct Folder: Hashable, Sendable {
    public var name: String
    public var children: [Folder]

    public init(name: String, children: [Folder]) {
        self.name = name
        self.children = children
    }
}

extension Folder: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.name = try Wire.decodeString(Wire.field(object, "name"), path + ".name")
        self.children = try Wire.decodeArray(Wire.field(object, "children"), path + ".children") { v, p in try Folder(wire: v, path: p) }
    }

    public var wire: WireValue {
        .object([
            "name": Wire.encodeString(name),
            "children": .array(children.map { $0.wire }),
        ])
    }
}

public indirect enum FetchError: Hashable, Sendable {
    case denied
    case notFound(path: String)
}

extension FetchError: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "denied":
            self = .denied
        case "notFound":
            self = .notFound(
                path: try Wire.decodeString(Wire.field(object, "path"), path + ".path")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .denied:
            return .object(["kind": .string("denied")])
        case let .notFound(p0):
            return .object([
                "kind": .string("notFound"),
                "path": Wire.encodeString(p0),
            ])
        }
    }
}

public indirect enum FetchResult: Hashable, Sendable {
    case success(value: Tag)
    case failure(error: FetchError)
    case transport(message: String)
}

extension FetchResult: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "success":
            self = .success(
                value: try Tag(wire: Wire.field(object, "value"), path: path + ".value")
            )
        case "failure":
            self = .failure(
                error: try FetchError(wire: Wire.field(object, "error"), path: path + ".error")
            )
        case "transport":
            self = .transport(
                message: try Wire.decodeString(Wire.field(object, "message"), path + ".message")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .success(p0):
            return .object([
                "kind": .string("success"),
                "value": p0.wire,
            ])
        case let .failure(p0):
            return .object([
                "kind": .string("failure"),
                "error": p0.wire,
            ])
        case let .transport(p0):
            return .object([
                "kind": .string("transport"),
                "message": Wire.encodeString(p0),
            ])
        }
    }
}

public indirect enum SaveResult: Hashable, Sendable {
    case success
    case failure(error: FetchError)
    case transport(message: String)
}

extension SaveResult: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "success":
            self = .success
        case "failure":
            self = .failure(
                error: try FetchError(wire: Wire.field(object, "error"), path: path + ".error")
            )
        case "transport":
            self = .transport(
                message: try Wire.decodeString(Wire.field(object, "message"), path + ".message")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .success:
            return .object(["kind": .string("success")])
        case let .failure(p0):
            return .object([
                "kind": .string("failure"),
                "error": p0.wire,
            ])
        case let .transport(p0):
            return .object([
                "kind": .string("transport"),
                "message": Wire.encodeString(p0),
            ])
        }
    }
}

public indirect enum SampleShellError: Hashable, Sendable, Error {
    case denied
    case offline(reason: String)
    case cancelled
}

extension SampleShellError: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "denied":
            self = .denied
        case "offline":
            self = .offline(
                reason: try Wire.decodeString(Wire.field(object, "reason"), path + ".reason")
            )
        case "cancelled":
            self = .cancelled
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .denied:
            return .object(["kind": .string("denied")])
        case let .offline(p0):
            return .object([
                "kind": .string("offline"),
                "reason": Wire.encodeString(p0),
            ])
        case .cancelled:
            return .object(["kind": .string("cancelled")])
        }
    }
}

// MARK: - 셸 기능

/// 셸 기능 `SampleStorage`. `SampleShellError` 등 선언한 오류는 `failure`, 그 밖의 오류는 `transport`로 보낸다.
@MainActor
public protocol SampleStorageShell: AnyObject {
    func load(key: String) async throws -> Tag?
    func save(tag: Tag, key: String) async throws
    func count() async throws -> Int64
}

/// `ChannelStore.shell`에 넣는다. 구현이 없는 셸 기능·함수, 읽을 수 없는 인자는 `transport`로 답한다.
@MainActor
public final class ChannelContractShell: ChannelShell {
    public var sampleStorage: (any SampleStorageShell)?

    public init() {}

    public func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        switch capability {
        case "SampleStorage":
            guard let shell = sampleStorage else {
                reply(.transport("no handler for shell capability 'SampleStorage'"))
                return
            }
            handleSampleStorage(shell, method: method, args: args, reply: reply)
        default:
            reply(.transport("unknown shell capability '\(capability)'"))
        }
    }

    private func handleSampleStorage(_ shell: any SampleStorageShell, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        switch method {
        case "load":
            let arg0: String
            do {
                arg0 = try Wire.decodeString(Wire.field(args, "key"), "$.args.key")
            } catch {
                reply(.transport("unreadable arguments: \(error)"))
                return
            }
            Task { @MainActor in
                do {
                    let value = try await shell.load(key: arg0)
                    reply(.success(Wire.encodeOptional(value) { $0.wire }))
                } catch let error as SampleShellError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        case "save":
            let arg0: Tag
            let arg1: String
            do {
                arg0 = try Tag(wire: Wire.field(args, "tag"), path: "$.args.tag")
                arg1 = try Wire.decodeString(Wire.field(args, "key"), "$.args.key")
            } catch {
                reply(.transport("unreadable arguments: \(error)"))
                return
            }
            Task { @MainActor in
                do {
                    try await shell.save(tag: arg0, key: arg1)
                    reply(.success(nil))
                } catch let error as SampleShellError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        case "count":
            Task { @MainActor in
                do {
                    let value = try await shell.count()
                    reply(.success(Wire.encodeInt64(value)))
                } catch let error as SampleShellError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        default:
            reply(.transport("unknown method '\(method)' of shell capability 'SampleStorage'"))
        }
    }
}
