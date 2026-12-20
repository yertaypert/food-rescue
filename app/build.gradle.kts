plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

val useFirebaseEmulator = providers.gradleProperty("foodRescueFirebaseEmulator")
    .map(String::toBoolean).orElse(false)
val firebaseEmulatorHost = providers.gradleProperty("foodRescueFirebaseEmulatorHost").orElse("10.0.2.2")
val geoapifyKey = providers.gradleProperty("foodRescueGeoapifyKey")
    .orElse(providers.environmentVariable("FOOD_RESCUE_GEOAPIFY_KEY")).orElse("")

android {
    namespace = "com.yertaypert.foodrescue"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.yertaypert.foodrescue"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"

        buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
        buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"10.0.2.2\"")
        val mapKey = geoapifyKey.get().trim()
        require(mapKey.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        buildConfigField("String", "GEOAPIFY_KEY", "\"$mapKey\"")
        manifestPlaceholders["foodRescueCleartext"] = "false"
        manifestPlaceholders["foodRescueFirebaseAutoInit"] = "true"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            val local = useFirebaseEmulator.get()
            val host = firebaseEmulatorHost.get()
            require(host == "10.0.2.2" || host == "127.0.0.1") {
                "Use 10.0.2.2 for the Android emulator or 127.0.0.1 with adb reverse."
            }
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$host\"")
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", local.toString())
            manifestPlaceholders["foodRescueCleartext"] = local.toString()
            manifestPlaceholders["foodRescueFirebaseAutoInit"] = (!local).toString()
        }
        release {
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
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("org.maplibre.gl:android-sdk-opengl:12.0.1")
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.play.services.location)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
