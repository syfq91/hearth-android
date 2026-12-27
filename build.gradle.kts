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

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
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
