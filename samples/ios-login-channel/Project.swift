import ProjectDescription

// 채널 경로 로그인 샘플(ADR-0021). 실행 전에 루트에서
// `./gradlew :samples:login-channel:assembleLoginChannelDebugXCFramework`로 Kotlin 프레임워크를 만든다.
let project = Project(
    name: "LoginChannelSample",
    packages: [
        .local(path: "../../swift/RIBsKMPChannel"),
    ],
    targets: [
        .target(
            name: "LoginChannelSample",
            destinations: .iOS,
            product: .app,
            bundleId: "com.carti.ribs.samples.loginchannel",
            deploymentTargets: .iOS("17.0"),
            infoPlist: .extendingDefault(with: ["UILaunchScreen": [:]]),
            sources: ["Sources/**"],
            dependencies: [
                .xcframework(path: "../login-channel/build/XCFrameworks/debug/LoginChannel.xcframework"),
                .package(product: "RIBsKMPChannel"),
            ],
            settings: .settings(base: ["SWIFT_VERSION": "6.0"])
        ),
    ]
)
