plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
}

// 기술 Infrastructure. HTTP 전송 셸 기능(HttpTransport)과 Ktor 구현, 인증 헤더, 오류 본문 해석. 업무 영역을 모른다(ADR-0013, ADR-0029).
kotlin {
    jvm()
    android {
        namespace = "com.carti.ribs.samples.multi.network"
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
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        // 타깃마다 Ktor 엔진 하나. KtorHttpTransport의 HttpClient()가 이 엔진을 고른다(ADR-0013).
        jvmMain.dependencies { implementation(libs.ktor.client.okhttp) }
        androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        jsMain.dependencies { implementation(libs.ktor.client.js) }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}
