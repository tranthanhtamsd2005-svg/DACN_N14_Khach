plugins {
    alias(libs.plugins.android.application)
}

val debugApiBaseUrl = providers.gradleProperty("homemateApiBaseUrl")
    .orElse("http://10.0.2.2:8080/").get()
val releaseApiBaseUrl = providers.gradleProperty("homemateReleaseApiBaseUrl")
    .orElse("").get()
require(Regex("https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?/").matches(debugApiBaseUrl)) {
    "homemateApiBaseUrl must be an HTTP(S) base URL ending in /."
}
require(releaseApiBaseUrl.isEmpty() ||
    Regex("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?/").matches(releaseApiBaseUrl)) {
    "homemateReleaseApiBaseUrl must be HTTPS and end in /."
}

android {
    namespace = "com.homemate.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.homemate.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.material)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
