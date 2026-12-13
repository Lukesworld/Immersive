plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "io.newmanventures.forma"
    compileSdk = 35
    defaultConfig {
        // Development identity; original migration requires original code and signer evidence.
        applicationId = "io.newmanventures.forma"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.0.1-internal"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}
kotlin { jvmToolchain(17) }
dependencies { testImplementation("junit:junit:4.13.2") }
