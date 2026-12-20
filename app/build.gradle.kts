plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.m54logger"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.m54logger"
        minSdk = 26
        targetSdk = 30
        versionCode = 2
        versionName = "2.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
}

