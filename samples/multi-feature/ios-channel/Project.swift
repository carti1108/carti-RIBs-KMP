import ProjectDescription

// 채널 경로 multi-feature 앱(ADR-0021, ADR-0027). 실행 전에 루트에서
// `./gradlew :samples:multi-feature:export:ios-channel:assembleMultiFeatureChannelDebugXCFramework`로 Kotlin 프레임워크를 만든다.
let project = Project(
    name: "MultiFeatureChannelSample",
    packages: [
        .local(path: "../../../swift/RIBsKMPChannel"),
    ],
    targets: [
        .target(
            name: "MultiFeatureChannelSample",
            destinations: .iOS,
            product: .app,
            bundleId: "com.carti.ribs.samples.multichannel",
            deploymentTargets: .iOS("17.0"),
            infoPlist: .extendingDefault(with: ["UILaunchScreen": [:]]),
            sources: ["Sources/**"],
            dependencies: [
                .xcframework(path: "../export/ios-channel/build/XCFrameworks/debug/MultiFeatureChannel.xcframework"),
                .package(product: "RIBsKMPChannel"),
            ],
            settings: .settings(base: ["SWIFT_VERSION": "6.0"])
        ),
    ]
)
