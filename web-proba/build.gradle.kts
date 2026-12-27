import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    kotlin("multiplatform") version "2.4.10"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10"
    id("org.jetbrains.compose") version "1.12.0"
    id("com.google.devtools.ksp") version "2.3.11"
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "proba"
        browser {
            commonWebpackConfig { outputFileName = "proba.js" }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:1.12.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.12.0")
            implementation("org.jetbrains.compose.ui:ui:1.12.0")
            implementation("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("androidx.room3:room3-runtime:3.0.3")
        }
        wasmJsMain.dependencies {
            implementation("androidx.sqlite:sqlite-web:2.7.1")
            implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
            implementation(npm("proba-worker", file("worker")))
        }
    }
}

dependencies {
    add("kspWasmJs", "androidx.room3:room3-compiler:3.0.3")
}

// The sound of the app itself, so that there is no second copy of it.
tasks.named<ProcessResources>("wasmJsProcessResources") {
    from("../app/src/main/res/raw/gong.wav")
}
