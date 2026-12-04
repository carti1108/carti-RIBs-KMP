plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// 보안 저장소 셸 기능(ADR-0017). 공유 코드는 인터페이스만 갖는다. iOS 채널 앱은 secure-storage-channel 어댑터를 쓴다(ADR-0023).
// 구현은 셸에 있다: Android Keystore(android-app), iOS Keychain(ios/App), 웹 메모리(export/web-app).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.securestorage"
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
            api(project(":ribs-core"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
