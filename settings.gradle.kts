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
}
include(":samples:multi-feature:data:todo-data")
include(":samples:multi-feature:data:secure-storage")
include(":samples:multi-feature:data:secure-storage-channel")
include(":samples:multi-feature:app-root")
include(":samples:multi-feature:export:ios-channel")
include(":samples:multi-feature:export:web-app")
include(":samples:multi-feature:android-app")
