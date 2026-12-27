import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// The web app: the shared app of :shared in the browser. The database runs in the SQLite worker of worker/ (an npm
// package, bundled by webpack); the rest is the shared AppGraph with the browser's parts.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "tawa"
        browser {
            commonWebpackConfig { outputFileName = "tawa.js" }
        }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":shared"))
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            implementation(libs.compose.mp.material3)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(npm("tawa-worker", file("worker")))
        }
    }
}
