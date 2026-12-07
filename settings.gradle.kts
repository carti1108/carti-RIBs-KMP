rootProject.name = "carti-ribs-kmp"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

include(":ribs-core")
include(":ribs-testing")
include(":ribs-channel")
include(":ribs-swift-gen")
include(":ribs-compose")
include(":samples:login-shared")
include(":samples:login-channel")
include(":samples:android-login")
include(":ribs-web")
include(":samples:web-login")

// 피처 4개 모듈화 샘플(samples/multi-feature/README.md)
listOf("login", "signup", "todo", "settings").forEach { feature ->
    include(":samples:multi-feature:feature:$feature-api")
    include(":samples:multi-feature:feature:$feature-impl")
    include(":samples:multi-feature:feature:$feature-testing")
}
// Core 계층 모듈(ADR-0029). core/<계층>/<영역>-<계층>
listOf("auth", "todo").forEach { area ->
    include(":samples:multi-feature:core:domain:$area-domain")
    include(":samples:multi-feature:core:data:$area-data")
    include(":samples:multi-feature:core:infrastructure:$area-infrastructure")
    include(":samples:multi-feature:core:testing:$area-testing")
}
listOf("network", "secure-storage", "secure-storage-channel").forEach { tech ->
    include(":samples:multi-feature:core:infrastructure:$tech-infrastructure")
}
include(":samples:multi-feature:core:testing:network-testing")
include(":samples:multi-feature:app-root")
include(":samples:multi-feature:example")
include(":samples:multi-feature:export:ios-channel")
include(":samples:multi-feature:export:web-app")
include(":samples:multi-feature:android-app")
include(":samples:multi-feature:android-ui")
include(":samples:multi-feature:android-example")
