import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// The web app: the shared app of :shared in the browser. The database runs in the SQLite worker of worker/ (an npm
// package, bundled by webpack); the rest is the shared AppGraph with the browser's parts.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

// The gong sounds of the Android app, the same recordings as on the other platforms; the browser loads them by name
// (chime.wav, gong.wav, ...) from the page's folder.
val copyGongSounds = tasks.register<Sync>("copyGongSounds") {
    from("$rootDir/app/src/main/res/raw") {
        include("*.wav")
    }
    into(layout.buildDirectory.dir("generated/gongSounds"))
}

// The licences, under the same /tawa/ path as in the other apps; the licence screen reads them from the page's folder.
val copyLicences = tasks.register<Sync>("copyLicences") {
    from("$rootDir/NOTICE.md", "$rootDir/LICENSE", "$rootDir/THIRD_PARTY_NOTICES.md")
    into(layout.buildDirectory.dir("generated/licences/tawa"))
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
        wasmJsMain {
            resources.srcDir(layout.buildDirectory.dir("generated/gongSounds"))
            resources.srcDir(layout.buildDirectory.dir("generated/licences"))
        }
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

// The sounds have to be copied before the page's resources are processed.
tasks.matching { it.name.startsWith("wasmJs") && it.name.endsWith("ProcessResources") }.configureEach {
    dependsOn(copyGongSounds, copyLicences)
}
