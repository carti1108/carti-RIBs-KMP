plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// Auth 영역 Data. Repository 구현과 DataSource 인터페이스(ADR-0029). Infrastructure를 모른다.
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.auth.data"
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
            api(project(":samples:multi-feature:core:domain:auth-domain"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project(":samples:multi-feature:core:testing:auth-testing"))
        }
    }
}
