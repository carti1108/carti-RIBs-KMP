plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// 화면 하나만 띄우는 Example의 공유 조립(ADR-0029). UseCase는 Core Testing 대역과 Domain UseCaseImpl로 채운다.
// Data·Infrastructure에 의존하지 않는다. 플랫폼 Example(Android 데모 앱, 웹 ?example=)이 이 모듈을 쓴다.
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.example"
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
            listOf("login", "signup", "todo", "settings").forEach { screen ->
                api(project(":samples:multi-feature:feature:$screen-api"))
                implementation(project(":samples:multi-feature:feature:$screen-impl"))
                implementation(project(":samples:multi-feature:feature:$screen-testing"))
            }
            implementation(project(":samples:multi-feature:core:testing:auth-testing"))
            implementation(project(":samples:multi-feature:core:testing:todo-testing"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
