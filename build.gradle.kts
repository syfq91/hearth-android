import com.android.build.api.dsl.ApplicationExtension
import org.gradle.kotlin.dsl.configure
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.roborazzi) apply false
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
): String? =
    releaseKeystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    plugins.withId("com.android.application") {
        val root = rootProject
        extensions.configure<ApplicationExtension> {
            compileSdk = 37
            compileSdkMinor = 1

            defaultConfig {
                minSdk = 24
                targetSdk = 36
                versionCode = providers.gradleProperty("senjyaVersionCode").orNull?.toIntOrNull() ?: 1
                versionName =
                    providers.gradleProperty("senjyaVersionName").orNull?.takeIf { it.isNotBlank() } ?: "1.0.0"
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }

            signingConfigs {
                val storePath = releaseSigningValue("storeFile", "SENJYA_KEYSTORE_PATH")
                val storePassword = releaseSigningValue("storePassword", "SENJYA_KEYSTORE_PASSWORD")
                val keyAlias = releaseSigningValue("keyAlias", "SENJYA_KEY_ALIAS")
                val keyPassword = releaseSigningValue("keyPassword", "SENJYA_KEY_PASSWORD")
                if (storePath != null && storePassword != null && keyAlias != null && keyPassword != null) {
                    create("release") {
                        storeFile = root.file(storePath)
                        this.storePassword = storePassword
                        this.keyAlias = keyAlias
                        this.keyPassword = keyPassword
                    }
                }
            }

            buildTypes {
                debug {
                    applicationIdSuffix = ".debug"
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

            lint {
                // targetSdk is fixed by the project's AGENTS.md compatibility decision.
                disable += "OldTargetApi"
            }
        }
    }
}

allprojects {
    dependencyLocking {
        lockAllConfigurations()
    }

    tasks.register("resolveAndLockAll") {
        description = "Resolves this project's configurations so dependency locks can be written."
        group = "build setup"
        notCompatibleWithConfigurationCache("Resolves every configuration of the project")

        doLast {
            project.configurations
                .filter { it.isCanBeResolved }
                .forEach { it.incoming.resolutionResult.allComponents }
        }
    }
}
