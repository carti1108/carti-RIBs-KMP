plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 화면별 Example(ADR-0029). 화면마다 런처 아이콘이 하나씩 있고, 그 화면만 실제 Builder·Interactor로 띄운다.
// UseCase는 Core Testing 대역이라 네트워크와 저장소 없이 돈다. 조립은 공유 모듈 example이 한다.
android {
    namespace = "com.carti.ribs.samples.multi.android.example"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.carti.ribs.samples.multi.android.example"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":samples:multi-feature:example"))
    implementation(project(":samples:multi-feature:android-ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}
