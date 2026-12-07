plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// 피처 화면의 Compose 구현(ADR-0011 어댑터). 앱과 화면별 데모가 같이 쓴다. 피처 -api만 안다.
android {
    namespace = "com.carti.ribs.samples.multi.android.ui"
    compileSdk = 37
    defaultConfig {
        minSdk = 24
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    listOf("login", "signup", "todo", "settings").forEach { screen ->
        api(project(":samples:multi-feature:feature:$screen-api"))
    }
    api(project(":ribs-compose"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
