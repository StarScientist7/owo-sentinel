import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// release key lives OUTSIDE the repo: ~/.android-keys/owo-sentinel.properties (same key as the other OWO apps)
val keyProps = Properties().apply {
    val f = file(System.getProperty("user.home") + "/.android-keys/owo-sentinel.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
android {
    namespace = "com.owo.sentinel"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.owo.sentinel"
        minSdk = 30
        targetSdk = 34
        versionCode = 5
        versionName = "2.0"
    }
    signingConfigs {
        if (keyProps.containsKey("storeFile")) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; signingConfigs.findByName("release")?.let { signingConfig = it } }
        create("restore") { initWith(getByName("release")); isDebuggable = true; matchingFallbacks += listOf("release") }
        // test copy (com.owo.sentinel.test) sits beside the real app; only it accepts the OWO test hook
        getByName("debug") { applicationIdSuffix = ".test"; versionNameSuffix = "-test" }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
