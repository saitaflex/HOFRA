plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.hofra.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.hofra.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Online payments in TEST MODE until the payment server (functions/) and merchant keys are set up.
        buildConfigField("boolean", "PAYMENTS_SANDBOX", "true")
        // Phones (arm64) + emulator (x86_64); keeps the APK smaller (ONNX Runtime is native code).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildFeatures {
        buildConfig = true
    }

    androidResources {
        noCompress += "onnx"   // the AI model is read straight from the APK
    }

    signingConfigs {
        // Release key lives OUTSIDE the repo; path and passwords come from ~/.gradle/gradle.properties
        // (HOFRA_STORE_FILE, HOFRA_STORE_PASSWORD, HOFRA_KEY_ALIAS, HOFRA_KEY_PASSWORD).
        create("release") {
            val storeFilePath = providers.gradleProperty("HOFRA_STORE_FILE").orNull
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = providers.gradleProperty("HOFRA_STORE_PASSWORD").orNull
                keyAlias = providers.gradleProperty("HOFRA_KEY_ALIAS").orNull
                keyPassword = providers.gradleProperty("HOFRA_KEY_PASSWORD").orNull
            }
        }
    }

    // Device tests normally run on debug; -PtestBuildType=release runs them on the signed build.
    testBuildType = (project.findProperty("testBuildType") as String?) ?: "debug"
    buildTypes {
        release {
            optimization {
                enable = false
            }
            if (providers.gradleProperty("HOFRA_STORE_FILE").isPresent) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-firestore")

    // US-01 Report a pothole (Oussama)
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("androidx.work:work-runtime:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Full app
    implementation("com.google.firebase:firebase-auth")          // phone (SMS once) + password login
    implementation("com.google.firebase:firebase-functions")     // payment server (createPayment)
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.browser:browser:1.8.0")             // provider checkout in a Custom Tab
    implementation("org.osmdroid:osmdroid-android:6.1.20")       // OpenStreetMap, no API key
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0") // on-device YOLOv8n pothole AI
}