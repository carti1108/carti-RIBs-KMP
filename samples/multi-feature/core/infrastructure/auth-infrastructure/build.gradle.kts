plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// Auth 영역 Infrastructure. AuthLocalDataSource를 보안 저장소 셸 기능으로 구현한다(ADR-0029).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.auth.infrastructure"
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
            api(project(":samples:multi-feature:core:data:auth-data"))
            api(project(":samples:multi-feature:core:infrastructure:secure-storage-infrastructure"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)

        }
    }
}
