plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "org.forescoop.ventus.core"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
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
    }
}

val fineTuneAssets = layout.projectDirectory.dir("build/generated/fineTuneAssets").asFile.also { it.mkdirs() }
val copyFineTune by tasks.registering(Copy::class) {
    from(rootProject.file("../Sources/Ventus/Resources/WindguruFineTune.json"))
    into(fineTuneAssets)
}
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addStaticSourceDirectory(fineTuneAssets.path)
    }
}
tasks.named("preBuild") { dependsOn(copyFineTune) }

dependencies {
    api(libs.androidx.core.ktx)
    api(libs.androidx.datastore.preferences)
    api(libs.retrofit)
    api(libs.retrofit.gson)
    api(libs.gson)
    api(libs.okhttp.logging)
    api(libs.suncalc)
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.ui.graphics)
    api(libs.androidx.material.icons.extended)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)

    testImplementation(libs.junit)
}
