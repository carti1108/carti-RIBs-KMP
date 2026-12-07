plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.todo.impl"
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
            api(project(":samples:multi-feature:feature:todo-api"))
        }
        // Tests(ADR-0029): 자기 -testing과 Core 대역만 쓴다. *-data·*-infrastructure에 의존하지 않는다.
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project(":samples:multi-feature:feature:todo-testing"))
            implementation(project(":samples:multi-feature:core:testing:todo-testing"))
            implementation(project(":samples:multi-feature:core:testing:auth-testing"))
        }
    }
}
