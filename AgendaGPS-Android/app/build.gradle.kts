plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.luisdevlandez.agendagps"
    compileSdk {
        version = release(36) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.luisdevlandez.agendagps"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.2.1"
        // La app está solo en español
        androidResources.localeFilters += "es"
    }

    buildTypes {
        debug {
            // ./gradlew assembleDebug -PuseEmulators=true conecta con los emuladores
            // locales de Firebase, para probar sin tocar los datos reales
            val useEmulators = providers.gradleProperty("useEmulators").getOrElse("false")
            buildConfigField("boolean", "USE_EMULATORS", useEmulators)
        }
        release {
            buildConfigField("boolean", "USE_EMULATORS", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    bundle {
        // La app fija el español: Google Play no debe quitar esos textos en teléfonos en otro idioma
        language { enableSplit = false }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)

    testImplementation(libs.junit)
}
