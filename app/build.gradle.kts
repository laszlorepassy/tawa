import java.time.LocalDate
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
}

/**
 * The folder make_release_key.sh made, named by TAWA_SIGNING: the key store and a file with its password.
 * Without it everything but an installable release can still be built.
 */
val signingFolder = providers.environmentVariable("TAWA_SIGNING").orNull?.let(::File)
    ?.takeIf { it.resolve("release.jks").exists() }

android {
    namespace = "hu.repassylaszlo.tawa"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "hu.repassylaszlo.tawa"
        minSdk = 31
        targetSdk = 37
        // Android installs an update only over a lower code. The build scripts pass the minutes since 1970.
        versionCode = providers.gradleProperty("tawaVersionCode").orNull?.toInt() ?: 22
        versionName = providers.gradleProperty("tawaVersionName").orNull ?: LocalDate.now().toString()
        // publish.sh passes it, for the update check.
        manifestPlaceholders["tawaBuildTime"] = providers.gradleProperty("tawaBuildTime").orElse("").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The screenshots are only taken with `-Pscreens`.
        if (!providers.gradleProperty("screens").isPresent) {
            testInstrumentationRunnerArguments["notAnnotation"] = "hu.repassylaszlo.tawa.core.ui.ScreensOnly"
        }
    }

    signingConfigs {
        signingFolder?.let { folder ->
            create("release") {
                storeFile = folder.resolve("release.jks")
                storePassword = folder.resolve("password").readText().trimEnd()
                keyAlias = "tawa"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        release {
            // `null` without the key, which makes an unsigned APK instead of an error.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    // AGP embeds the dependency list in the APK/AAB encrypted with a Google key: only Google can
    // read it, and F-Droid rejects APKs that carry it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Drops the other translations bundled in library resources (Material 3 and others), so their
    // strings are in the same language as the app's own, whatever the device language is.
    androidResources {
        localeFilters += listOf("en", "hu")
    }

    // MigrationTest builds the databases of earlier versions from their exported schemas.
    sourceSets.getByName("androidTest").assets.directories.add("$rootDir/shared/schemas")

    testOptions {
        unitTests {
            // android.jar's classes throw in unit tests; this makes them return 0 or null.
            isReturnDefaultValues = true
        }
    }
}

// ControlStrokeCallSiteTest and ViewModelTeardownCallSiteTest read the sources as text.
tasks.withType<Test>().configureEach {
    systemProperty("tawa.mainSourceDir", layout.projectDirectory.dir("src/main/kotlin").asFile.absolutePath)
    systemProperty(
        "tawa.androidTestSourceDir",
        layout.projectDirectory.dir("src/androidTest/kotlin").asFile.absolutePath,
    )
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":shared"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room3.runtime)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.code.scanner)

    testImplementation(libs.junit)
    // Not chosen by itself in an Android module.
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // For what is outside the app's process, such as the system's permission dialog.
    androidTestImplementation(libs.androidx.test.uiautomator)

    debugImplementation(libs.androidx.compose.ui.tooling)
    // The empty Activity of createComposeRule.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// androidx.test:core 1.7.0 and Espresso ask for concurrent-futures 1.2.0, but the app ships 1.1.0 (work-runtime, core).
// The tests must resolve like the app (AGP's consistent resolution, where the androidx.concurrent group is atomic),
// so they keep 1.1.0. Test configurations only: the APK is unchanged.
configurations.matching { it.name.contains("AndroidTest") }.configureEach {
    resolutionStrategy.force(
        "androidx.concurrent:concurrent-futures:1.1.0",
        "androidx.concurrent:concurrent-futures-ktx:1.1.0",
    )
}

// ui-test-junit4 asks for an older Espresso, which calls a method Android 17 no longer has.
configurations.all {
    resolutionStrategy {
        force(
            "androidx.test.espresso:espresso-core:3.7.0",
            "androidx.test.espresso:espresso-idling-resource:3.7.0",
            "androidx.test:monitor:1.8.0",
        )
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

// Their default is the version of the JDK that runs Gradle, which detekt may not know yet.
tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "11" }
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach { jvmTarget = "11" }

/** AGP's artifact-type attribute, used to ask a configuration for jars instead of raw `.aar`s. */
private val ARTIFACT_TYPE_ATTRIBUTE = org.gradle.api.attributes.Attribute.of("artifactType", String::class.java)

// detekt makes no task with type resolution for an AGP 9 module, and without it ForbiddenMethodCall finds
// nothing. It needs the libraries as jars (an .aar is unreadable to it) and android.jar.
val detektMain by tasks.registering(io.gitlab.arturbosch.detekt.Detekt::class) {
    description = "Runs detekt on :app main sources with type resolution."
    setSource(files("src/main/kotlin"))
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    classpath.setFrom(
        configurations.getByName("debugCompileClasspath").incoming.artifactView {
            attributes.attribute(ARTIFACT_TYPE_ATTRIBUTE, "android-classes-jar")
        }.files,
        tasks.named("compileDebugKotlin").map { it.outputs.files },
        androidComponents.sdkComponents.bootClasspath,
    )
    jvmTarget = "11"
    reports {
        html.required.set(false)
        xml.required.set(false)
        txt.required.set(false)
        sarif.required.set(false)
        md.required.set(false)
    }
}

tasks.named("check") {
    dependsOn(detektMain)
}
