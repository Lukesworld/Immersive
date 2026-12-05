plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.immersive.app"
    compileSdk = 36
    defaultConfig { applicationId = "com.immersive.app"; minSdk = 29; targetSdk = 36; versionCode = 8; versionName = "5.2.0-interaction-dev" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { debug { applicationIdSuffix = ".superdebug" }; release { isMinifyEnabled = false } }
    val keyPath = System.getenv("IMMERSIVE_KEYSTORE")
    if (!keyPath.isNullOrBlank()) {
        signingConfigs.create("upload") {
            storeFile = file(keyPath); storePassword = System.getenv("IMMERSIVE_STORE_PASSWORD")
            keyAlias = System.getenv("IMMERSIVE_KEY_ALIAS"); keyPassword = System.getenv("IMMERSIVE_KEY_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("upload")
    }
}
kotlin { jvmToolchain(17) }

// Build without the native AAR remains possible for diagnosing Android separately.
dependencies { implementation(fileTree("libs") { include("immersive-policy.aar") }) }
