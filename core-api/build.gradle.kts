plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.openapi.generator)
}

android {
    namespace = "com.hearth.android.core.api"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    testFixtures {
        enable = true
    }

    testOptions {
        unitTests.all { test ->
            listOf("hearth.test.url", "hearth.test.user", "hearth.test.password").forEach { prop ->
                System.getProperty(prop)?.let { value ->
                    test.systemProperty(prop, value)
                }
            }
        }
    }

    sourceSets {
        getByName("main") {
            kotlin.srcDir(
                layout.buildDirectory
                    .dir("generated/openapi/src/main/kotlin")
                    .get()
                    .asFile,
            )
        }
    }
}

val preparedOpenApiSpec =
    layout.buildDirectory.file("openapi/hearth-openapi.json")

// FastAPI emits plain {"type": "integer"} for byte counts; mark *_bytes as int64 so >2 GiB files don't overflow Int.
val prepareOpenApiSpec =
    tasks.register("prepareOpenApiSpec") {
        val inputFile = layout.projectDirectory.file("openapi/hearth-openapi.json")
        inputs.file(inputFile)
        outputs.file(preparedOpenApiSpec)
        doLast {
            val raw = inputFile.asFile.readText()
            val fixed =
                raw
                    .replace(
                        Regex("""("(?:[a-z0-9_]*_bytes)"\s*:\s*\{[^{}]*?"type"\s*:\s*"integer")(?!\s*,\s*"format")"""),
                        """$1,"format":"int64"""",
                    ).replace(
                        Regex("""("(?:[a-z0-9_]*_bytes)"\s*:\s*\{\s*"anyOf"\s*:\s*\[\s*\{\s*"type"\s*:\s*"integer")(?!\s*,\s*"format")"""),
                        """$1,"format":"int64"""",
                    )
            val outFile = preparedOpenApiSpec.get().asFile
            outFile.parentFile.mkdirs()
            outFile.writeText(fixed)
        }
    }

openApiGenerate {
    generatorName.set("kotlin")
    library.set("jvm-retrofit2")
    inputSpec.set(
        preparedOpenApiSpec
            .get()
            .asFile.absolutePath,
    )
    outputDir.set(
        layout.buildDirectory
            .dir("generated/openapi")
            .get()
            .asFile.absolutePath,
    )
    packageName.set("com.hearth.android.core.api.generated")
    configOptions.set(
        mapOf(
            "serializationLibrary" to "moshi",
            "useCoroutines" to "true",
            "dateLibrary" to "string",
            "enumPropertyNaming" to "UPPERCASE",
            "omitGradleWrapper" to "true",
        ),
    )
    globalProperties.set(
        mapOf(
            "apis" to "",
            "models" to "",
            "supportingFiles" to "",
        ),
    )
}

tasks.named("openApiGenerate") {
    dependsOn(prepareOpenApiSpec)
}

tasks.named("preBuild") {
    dependsOn("openApiGenerate")
}

tasks.matching { it.name.startsWith("runKtlint") && it.name.endsWith("MainSourceSet") }.configureEach {
    dependsOn("openApiGenerate")
}

ktlint {
    filter {
        exclude { entry ->
            entry.file.path.contains("/generated/")
        }
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    api(project(":core-model"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.scalars)
    implementation(libs.retrofit.converter.moshi)
    implementation(libs.moshi.kotlin)
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testFixturesImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockwebserver)
}
