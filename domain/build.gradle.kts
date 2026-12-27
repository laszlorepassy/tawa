// What the app is about, without screens, storage or anything of a system. It is compiled for every platform.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.detekt)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }
    }

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    source.setFrom(files("src"))
}

// Their default is the version of the JDK that runs Gradle, which detekt may not know yet.
tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "11" }
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach { jvmTarget = "11" }

// Unlike `detekt`, it has type resolution, which ForbiddenMethodCall needs.
val detektMain = tasks.register<io.gitlab.arturbosch.detekt.Detekt>("detektMain") {
    description = "Runs detekt on the main sources of :domain with type resolution."
    setSource(files("src/commonMain/kotlin"))
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    classpath.setFrom(
        kotlin.jvm().compilations.getByName("main").output.classesDirs,
        configurations.getByName("jvmCompileClasspath"),
    )
}

tasks.named("check") {
    dependsOn(detektMain)
}
