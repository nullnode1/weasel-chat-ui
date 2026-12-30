plugins {
    id("com.android.application") version "8.8.2"
    id("org.jetbrains.kotlin.android") version "2.1.20"
    id("com.chaquo.python") version "16.1.0"
}
android {
    buildFeatures { buildConfig = true }
    namespace = "app.weasel.studio24"
    compileSdk = 35
    packaging.resources.merges += "META-INF/LICENSE.txt"
    defaultConfig {
        applicationId = "app.weasel.studio24"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        minSdk = 26
        targetSdk = 34
        versionCode = 24
        versionName = "1.0.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8) } }
dependencies {
    implementation("com.caverock:androidsvg-aar:1.4")
    listOf("commonmark","commonmark-ext-gfm-tables","commonmark-ext-gfm-strikethrough","commonmark-ext-task-list-items").forEach { implementation("org.commonmark:$it:0.24.0") }
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("org.jsoup:jsoup:1.18.3")
}

chaquopy {
    defaultConfig {
        version = "3.11"
        extractPackages("certifi")
        pip {
            install("requests==2.34.2")
            install("beautifulsoup4==4.15.0")
        }
    }
}
