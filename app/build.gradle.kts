plugins {
    id("com.android.application")
}

android {
    namespace = "com.closeallapps"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.closeallapps"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.4"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// No libraries: the app uses only Android's own built-in APIs.
