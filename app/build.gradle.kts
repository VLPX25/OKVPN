plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val runNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 10
android {
    namespace = "com.okvpn.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.okvpn.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 100 + runNum
        versionName = "1.4.$runNum"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" }
}
dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.wireguard.android:tunnel:1.0.20230706")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
