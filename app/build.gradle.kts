plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "ru.carmonitor.obd"
    compileSdk = 35
    defaultConfig {
        applicationId = "ru.carmonitor.obd"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
}
