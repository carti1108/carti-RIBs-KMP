plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
}

// Todo 영역 Data. Repository 구현, DataSource 인터페이스, DTO와 DTO→Entity 변환(ADR-0029).\n// DTO에는 @Serializable만 붙이고, JSON 문자열 해석은 todo-infrastructure가 한다.
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.todo.data"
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
            api(project(":samples:multi-feature:core:domain:todo-domain"))
            api(libs.kotlinx.serialization.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project(":samples:multi-feature:core:testing:todo-testing"))
        }
    }
}
