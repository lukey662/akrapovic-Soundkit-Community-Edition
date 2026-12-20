import org.gradle.api.GradleException

// Release signing reads environment variables first, then the git-ignored `.env.local` at the repo root.
val localEnv: Map<String, String> = rootProject.file(".env.local").takeIf { it.isFile }
    ?.readLines()
    ?.map { it.trim() }
    ?.filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
    ?.associate { line ->
        val (key, value) = line.removePrefix("export ").split("=", limit = 2)
        key.trim() to value.trim().removeSurrounding("\"").removeSurrounding("'")
    }
    .orEmpty()

fun releaseSigningInput(name: String): String? =
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() } ?: localEnv[name]

val releaseSigningInputs = mapOf(
    "ANDROID_RELEASE_STORE_FILE" to releaseSigningInput("ANDROID_RELEASE_STORE_FILE"),
    "ANDROID_RELEASE_STORE_PASSWORD" to releaseSigningInput("ANDROID_RELEASE_STORE_PASSWORD"),
    "ANDROID_RELEASE_KEY_ALIAS" to releaseSigningInput("ANDROID_RELEASE_KEY_ALIAS"),
    "ANDROID_RELEASE_KEY_PASSWORD" to releaseSigningInput("ANDROID_RELEASE_KEY_PASSWORD"),
)
val missingReleaseSigningInputs = releaseSigningInputs
    .filterValues { it.isNullOrBlank() }
    .keys

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "com.akrapovic.soundkit.community"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.akrapovic.soundkit.community"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "0.3.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        getByName("debug")
        create("release") {
            // Values are supplied only by the release environment; never add them to source control.
            if (missingReleaseSigningInputs.isEmpty()) {
                storeFile = file(requireNotNull(releaseSigningInputs.getValue("ANDROID_RELEASE_STORE_FILE")))
                storePassword = requireNotNull(releaseSigningInputs.getValue("ANDROID_RELEASE_STORE_PASSWORD"))
                keyAlias = requireNotNull(releaseSigningInputs.getValue("ANDROID_RELEASE_KEY_ALIAS"))
                keyPassword = requireNotNull(releaseSigningInputs.getValue("ANDROID_RELEASE_KEY_PASSWORD"))
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-Xjsr305=strict",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

}

gradle.taskGraph.whenReady {
    val releaseArtifactRequested = allTasks.any { task ->
        task.project == project &&
            task.name in setOf("assembleRelease", "bundleRelease", "packageRelease")
    }
    if (!releaseArtifactRequested) return@whenReady

    if (missingReleaseSigningInputs.isNotEmpty()) {
        throw GradleException(
            "Release signing requires environment variables (or .env.local): " +
                missingReleaseSigningInputs.joinToString(", "),
        )
    }

    val keystore = file(requireNotNull(releaseSigningInputs.getValue("ANDROID_RELEASE_STORE_FILE")))
    if (!keystore.isFile) {
        throw GradleException(
            "ANDROID_RELEASE_STORE_FILE does not point to a readable keystore: ${keystore.absolutePath}",
        )
    }
}

kapt {
    correctErrorTypes = true
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    dependsOn("testDebugUnitTest")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.car.app)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    implementation(libs.timber)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)

    kapt(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}


// Paparazzi goldens render clock times from fixed timestamps; pin zone and locale so CI matches them.
tasks.withType<Test>().configureEach {
    systemProperty("user.timezone", "Australia/Sydney")
    systemProperty("user.language", "en")
    systemProperty("user.country", "AU")
}
