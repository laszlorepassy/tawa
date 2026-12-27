import java.io.File
import java.security.MessageDigest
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

// The site the browser loads: the build's files, the page's own files (manifest, icons), and the service worker. The
// service worker is the template site/sw.js with two things put in: the list of the files, and a cache name made of the
// hash of those files, so that a new build is a new cache and an unchanged one keeps the old.
val siteWithServiceWorker = tasks.register<Sync>("siteWithServiceWorker") {
    dependsOn("wasmJsBrowserDistribution")
    from(layout.buildDirectory.dir("dist/wasmJs/productionExecutable"))
    from("site") { exclude("sw.js") }
    into(layout.buildDirectory.dir("site"))
    inputs.file(file("site/sw.js"))
    doLast {
        val folder = destinationDir
        // The source maps are not for the browser to keep offline.
        val files = folder.walkTopDown()
            .filter { it.isFile && it.name != "sw.js" && it.extension != "map" }
            .map { it.relativeTo(folder).invariantSeparatorsPath }
            .sorted()
            .toList()
        val digest = MessageDigest.getInstance("SHA-256")
        // The template is in the hash too: a change of the worker's own code is a new cache, as a change of a file is.
        digest.update(file("site/sw.js").readBytes())
        files.forEach { name ->
            digest.update(name.toByteArray())
            digest.update(File(folder, name).readBytes())
        }
        val version = digest.digest().joinToString("") { "%02x".format(it) }.take(12)
        // The page is cached and answered as its folder: the redirect of /index.html is not used by the browser.
        val list = files.joinToString(",\n  ", prefix = "[\n  ", postfix = "\n]") {
            if (it == "index.html") "'./'" else "'$it'"
        }
        File(folder, "sw.js").writeText(
            file("site/sw.js").readText()
                .replace("__TAWA_CACHE__", "tawa-$version")
                .replace("__TAWA_FILES__", list),
        )
    }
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
