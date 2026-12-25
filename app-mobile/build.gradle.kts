import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

val releaseKeystoreProps =
    Properties().apply {
        val propsFile = rootProject.file("keystore.properties")
        if (propsFile.exists()) {
            propsFile.inputStream().use(::load)
        }
    }

fun releaseSigningValue(
    propKey: String,
    envKey: String,
): String? = releaseKeystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() } ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.hearth.android"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.hearth.android"
        minSdk = 24
        targetSdk = 36
        versionCode = providers.gradleProperty("hearthVersionCode").orNull?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("hearthVersionName").orNull?.takeIf { it.isNotBlank() } ?: "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val storePath = releaseSigningValue("storeFile", "HEARTH_KEYSTORE_PATH")
        val storePassword = releaseSigningValue("storePassword", "HEARTH_KEYSTORE_PASSWORD")
        val keyAlias = releaseSigningValue("keyAlias", "HEARTH_KEY_ALIAS")
        val keyPassword = releaseSigningValue("keyPassword", "HEARTH_KEY_PASSWORD")
        if (storePath != null && storePassword != null && keyAlias != null && keyPassword != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".diag"
            versionNameSuffix = "-diag"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

roborazzi {
    // Keep recorded baselines in the source tree so verifyRoborazziDebug
    // works from a clean checkout (the default build/outputs dir is wiped).
    outputDir.set(project.layout.projectDirectory.dir("src/test/screenshots"))
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":core-model"))
    implementation(project(":core-api"))
    implementation(project(":core-player"))
    implementation(project(":core-ui"))
    implementation(project(":feature-library"))
    implementation(project(":feature-video"))
    implementation(project(":feature-music"))
    implementation(project(":feature-reader"))
    implementation(project(":feature-settings"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
