plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.todo.api"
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
            api(project(":samples:multi-feature:core:domain:auth-domain"))
            api(project(":samples:multi-feature:core:domain:todo-domain"))
            // 뷰 계약의 상태·액션은 @Serializable이고 그대로 wire 타입이다(ADR-0027).
            api(libs.kotlinx.serialization.json)
        }
    }
}
