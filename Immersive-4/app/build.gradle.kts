plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.immersive.app"
    compileSdk = 36
    defaultConfig { applicationId = "com.immersive.app"; minSdk = 29; targetSdk = 36; versionCode = 5; versionName = "4.0.0-dev" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { release { isMinifyEnabled = false } }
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
