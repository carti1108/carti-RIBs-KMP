import ProjectDescription

// 채널 경로 로그인 샘플(ADR-0021). 실행 전에 루트에서
// `./gradlew :samples:login-channel:assembleLoginChannelDebugXCFramework`로 Kotlin 프레임워크를 만든다.
// 순수 뷰(LoggedOutView·LoggedInView·TodoViews)는 Obj-C 헤더 경로 샘플(ios-login)과 같은 파일을 쓴다. 경계만 다르게 붙여 비교한다.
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
            sources: [
                "Sources/**",
                "../ios-login/Sources/LoggedOutView.swift",
                "../ios-login/Sources/LoggedInView.swift",
                "../ios-login/Sources/TodoViews.swift",
            ],
            dependencies: [
                .xcframework(path: "../login-channel/build/XCFrameworks/debug/LoginChannel.xcframework"),
                .package(product: "RIBsKMPChannel"),
            ],
            settings: .settings(base: ["SWIFT_VERSION": "6.0"])
        ),
    ]
)
