plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// Settings 화면 -api 계약의 대역: 뷰, Listener Spy, Buildable Mock(ADR-0029). 구현(-impl)은 모른다. 테스트와 단언은 두지 않는다.
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.feature.settings.testing"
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
            api(project(":samples:multi-feature:feature:settings-api"))
        }
    }
}
