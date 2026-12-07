plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// network-infrastructure 대역. 요청을 기록하고 정해 둔 응답을 돌려주는 HttpTransport(ADR-0029).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.network.testing"
        compileSdk = 37
        minSdk = 24
    }
    js {
        nodejs()
        browser()
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":samples:multi-feature:core:infrastructure:network-infrastructure"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)

        }
    }
}
