plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

// Todo 영역 대역. UseCase Stub·Spy, Repository Fake, DataSource Fake, 샘플 Entity(ADR-0029). 테스트와 단언은 두지 않는다.
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.todo.testing"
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
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)

        }
    }
}
