// swift-tools-version: 6.0
import PackageDescription

// iOS·macOS 셸이 Kotlin 코어와 wire 채널로 말할 때 쓰는 런타임(ADR-0025, docs/wire-format.md).
// 화면 상태·액션 타입은 ribs-swift-gen이 스키마 JSON에서 만들고, 이 패키지의 WireValue·Wire를 쓴다.
// Kotlin 프레임워크에 의존하지 않는다.
let package = Package(
    name: "RIBsKMPChannel",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "RIBsKMPChannel", targets: ["RIBsKMPChannel"]),
    ],
    targets: [
        .target(name: "RIBsKMPChannel"),
        // Generated/Sample.swift는 ribs-swift-gen이 fixtures/wire/schema/Sample.json에서 만든다(:ribs-swift-gen:generateSampleSwift).
        .testTarget(name: "RIBsKMPChannelTests", dependencies: ["RIBsKMPChannel"]),
    ]
)
