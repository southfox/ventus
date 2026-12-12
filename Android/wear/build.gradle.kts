import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val buildStamp: String = providers.environmentVariable("VENTUS_BUILD_STAMP").orNull
    ?: ZonedDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))

android {
    namespace = "org.forescoop.ventus.wear"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.forescoop.ventus"
        minSdk = 30
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 36
        versionCode = providers.environmentVariable("ANDROID_VERSION_CODE").orNull?.toIntOrNull()?.plus(1) ?: 20
        versionName = "1.2.0 ($buildStamp)"
    }

    val releaseKeystore = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
        ?.let { file(it) }
        ?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
            }
        }
    }

    flavorDimensions += "app"
    productFlavors {
        create("store") {
            dimension = "app"
            buildConfigField("boolean", "VENTUS_DEV", "false")
        }
        create("dev") {
            dimension = "app"
            applicationIdSuffix = ".dev"
            buildConfigField("boolean", "VENTUS_DEV", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("org.forescoop.ventus:core")
    implementation("org.forescoop.ventus:openmeteo")
    implementation(project(":ui"))
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)
    implementation(libs.wear.input)
    implementation(libs.wear.tiles)
    implementation(libs.wear.protolayout)
    implementation(libs.wear.complications.data.source.ktx)
    implementation(libs.androidx.concurrent.futures.ktx)
    implementation(libs.androidx.ui.tooling.preview)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    debugImplementation(libs.androidx.ui.tooling)
}

val windguru = gradle.includedBuilds.any { it.name == "ventus-windguru" }

android.sourceSets {
    getByName("store").java.srcDir("src/providers/public/java")
    getByName("dev").java.srcDir(if (windguru) "src/providers/windguru/java" else "src/providers/public/java")
}

dependencies {
    if (windguru) "devImplementation"("org.forescoop.ventus:windguru")
}
