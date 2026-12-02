// 셸 기능 테스트 도구(ADR-0018). 테스트 소스에서만 의존한다. 타깃은 ribs-core와 같다.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    explicitApi()

    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {
        enabled.set(true)
    }

    jvm()
    android {
        namespace = "com.carti.ribs.testing"
        compileSdk = 37
        minSdk = 24
        withHostTestBuilder {}
    }
    js {
        nodejs()
        browser {
            testTask { useKarma { useChromeHeadless() } }
        }
    }
    iosArm64()
    iosSimulatorArm64()
    macosArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
