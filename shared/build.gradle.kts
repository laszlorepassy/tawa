import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// What the Android app and the later Windows app have in common. Both targets are JVMs, so java.time and the plain
// Kotlin :domain module can be used in commonMain; Android classes cannot.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.detekt)
}

kotlin {
    android {
        namespace = "hu.repassylaszlo.tawa.shared"
        compileSdk {
            version = release(37)
        }
        minSdk = 31
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
        // The common tests, run against the Android variants of the libraries too.
        withHostTest {
            isReturnDefaultValues = true
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    compilerOptions {
        // AppDatabaseConstructor, which Room requires, is an `expect object`: still a beta feature of Kotlin.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            implementation(libs.compose.mp.material3)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            api(libs.androidx.room.runtime)
            // Only the annotations: the Android app still injects these classes with Hilt.
            implementation(libs.javax.inject)
        }
        getByName("desktopMain").dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        commonTest.dependencies {
            implementation(kotlin("test-junit"))
            implementation(libs.junit)
            implementation(libs.mockk)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    source.setFrom(files("src"))
}

// Their default is the version of the JDK that runs Gradle, which detekt may not know yet.
tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "11" }
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach { jvmTarget = "11" }

// The tasks detekt makes for the targets check only the code generated for them, not commonMain. This one checks
// every main source, with the type resolution ForbiddenMethodCall needs.
val detektMain = tasks.register<io.gitlab.arturbosch.detekt.Detekt>("detektMain") {
    description = "Runs detekt on the main sources of :shared with type resolution."
    setSource(files("src/commonMain/kotlin", "src/androidMain/kotlin", "src/desktopMain/kotlin"))
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    val desktop = kotlin.jvm("desktop").compilations.getByName("main")
    // android.jar has the java classes too; without them nothing of java.time is found.
    classpath.setFrom(
        desktop.output.classesDirs,
        configurations.getByName("desktopCompileClasspath"),
        androidComponents.sdkComponents.bootClasspath,
    )
}

tasks.named("check") {
    dependsOn(detektMain)
}
