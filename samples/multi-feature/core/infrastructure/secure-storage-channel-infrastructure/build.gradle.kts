plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// 채널을 쓰는 셸(iOS·macOS Swift, ADR-0021)을 위한 보안 저장소 어댑터(ADR-0023).
// Obj-C 헤더로 export하는 secure-storage와 나눠, 기존 iOS 프레임워크에 kotlinx.serialization과 sealed 오류 타입이 들어가지 않게 한다.
kotlin {
    jvm()
    js {
        nodejs()
        browser()
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":samples:multi-feature:core:infrastructure:secure-storage-infrastructure"))
            api(project(":ribs-channel"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
