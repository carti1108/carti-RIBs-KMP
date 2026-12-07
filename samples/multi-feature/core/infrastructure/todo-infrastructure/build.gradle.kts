plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
}

// Todo 영역 Infrastructure. 할 일 API 요청·응답 해석과 TodoRemoteDataSource 구현, 샘플 서버(ADR-0029).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.todo.infrastructure"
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
            api(project(":samples:multi-feature:core:data:todo-data"))
            api(project(":samples:multi-feature:core:infrastructure:network-infrastructure"))
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project(":samples:multi-feature:core:testing:network-testing"))
        }
    }
}
