plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.login"
        compileSdk = 37
        minSdk = 24
    }
    js {
        nodejs()
        browser()
    }

    // iOS·macOS는 채널 경로로만 쓴다(ADR-0021, ADR-0027). 프레임워크는 samples/login-channel이 만든다.
    iosArm64()
    iosSimulatorArm64()
    macosArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":ribs-core"))
            // 뷰 계약의 상태·액션은 @Serializable이고 그대로 wire 타입이다(ADR-0027).
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
