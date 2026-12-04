plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// Android Compose 어댑터. iOS는 채널 런타임 swift/RIBsKMPChannel을 쓴다(ADR-0021).
android {
    namespace = "com.carti.ribs.compose"
    compileSdk = 37
    defaultConfig {
        minSdk = 24
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    explicitApi()
}

dependencies {
    api(project(":ribs-core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.activity.compose)
}
