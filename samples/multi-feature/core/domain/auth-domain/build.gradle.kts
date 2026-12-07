plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// Auth 영역 Domain. Entity, Repository 인터페이스, UseCase. 표준 라이브러리와 코루틴만 쓴다(ADR-0029).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.auth.domain"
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
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project(":samples:multi-feature:core:testing:auth-testing"))
        }
    }
}
