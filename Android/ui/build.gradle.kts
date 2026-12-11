plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.forescoop.ventus.ui"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    api("org.forescoop.ventus:core")
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.ui.graphics)
    api(libs.androidx.material.icons.extended)
    api(libs.androidx.ui)
    api(libs.androidx.material3)
    implementation(libs.androidx.ui.tooling.preview)

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.ui.tooling)
}
