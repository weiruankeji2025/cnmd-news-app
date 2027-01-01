plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.cnmdnews.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.cnmdnews.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 11
        versionName = "0.7.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // 纯 Android 框架实现, 无第三方依赖 (Kotlin 标准库由插件自动引入)
}
