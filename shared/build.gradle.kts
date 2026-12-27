import javax.xml.parsers.DocumentBuilderFactory
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.w3c.dom.Element

// What the apps have in common. commonMain is compiled for every platform; jvmCommonMain is what Android and the
// desktop do alike with the classes of Java.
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

/** Makes the enums [Str] and [Plural] from Android's `strings.xml`, and for Android the ids that belong to them. */
abstract class GenerateTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val strings: RegularFileProperty

    @get:OutputDirectory
    abstract val commonDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val androidDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(strings.get().asFile).documentElement
        val enums = listOf("Str" to "string", "Plural" to "plurals").associateWith { (_, tag) ->
            val found = root.getElementsByTagName(tag)
            (0 until found.length).map { (found.item(it) as Element).getAttribute("name") }
        }
        val header = "package hu.repassylaszlo.tawa.core.ui.text\n\n"
        commonDirectory.file("TextNames.kt").get().asFile.writeText(
            header + enums.entries.joinToString("\n") { (kind, names) ->
                "enum class ${kind.first} {\n${names.joinToString("") { "    $it,\n" }}}\n"
            },
        )
        androidDirectory.file("TextIds.kt").get().asFile.writeText(
            header + "import hu.repassylaszlo.tawa.shared.R\n\n" + enums.entries.joinToString("\n") { (kind, names) ->
                val (type, tag) = kind
                "val $type.id: Int\n    get() = when (this) {\n" +
                    names.joinToString("") { "        $type.$it -> R.$tag.$it\n" } + "    }\n"
            },
        )
    }
}

val generateTexts = tasks.register<GenerateTexts>("generateTexts") {
    strings = layout.projectDirectory.file("src/androidMain/res/values/strings.xml")
    commonDirectory = layout.buildDirectory.dir("generated/texts/common")
    androidDirectory = layout.buildDirectory.dir("generated/texts/android")
}

/** Puts the address of the relay, `tawa.syncRelay` in gradle.properties, into the code. */
abstract class GenerateRelayUrl : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:OutputDirectory
    abstract val directory: DirectoryProperty

    @TaskAction
    fun generate() {
        directory.file("RelayUrl.kt").get().asFile.writeText(
            "package hu.repassylaszlo.tawa.sync\n\n" +
                "/** Blank when the build has no relay, and so no sync. */\nconst val RELAY_URL = \"${url.get()}\"\n",
        )
    }
}

val generateRelayUrl = tasks.register<GenerateRelayUrl>("generateRelayUrl") {
    url = providers.gradleProperty("tawa.syncRelay").orElse("")
    directory = layout.buildDirectory.dir("generated/relayUrl")
}

/** Puts what the app is built from into the code: `TAWA_SOURCE`, made by build_source.py. */
abstract class GenerateBuiltFrom : DefaultTask() {
    @get:Input
    abstract val source: Property<String>

    @get:OutputDirectory
    abstract val directory: DirectoryProperty

    @TaskAction
    fun generate() {
        val text = source.get().replace(Regex("""[\\"$]""")) { "\\${it.value}" }
        directory.file("BuiltFrom.kt").get().asFile.writeText(
            "package hu.repassylaszlo.tawa.core.ui\n\n" +
                "/** The branch and the commit, see [versionLine]. Blank when the build does not know it. */\n" +
                "const val BUILT_FROM = \"$text\"\n",
        )
    }
}

val generateBuiltFrom = tasks.register<GenerateBuiltFrom>("generateBuiltFrom") {
    source = providers.environmentVariable("TAWA_SOURCE").orElse("")
    directory = layout.buildDirectory.dir("generated/builtFrom")
}

/** The desktop app reads the texts and the sounds of the Android one from its jar. */
val copyDesktopResources = tasks.register<Sync>("copyDesktopResources") {
    from("src/androidMain/res") {
        include("values/strings.xml", "values-hu/strings.xml")
        into("tawa")
    }
    from("$rootDir/app/src/main/res/raw") {
        include("*.wav")
        into("tawa")
    }
    into(layout.buildDirectory.dir("generated/desktopResources"))
}

/** The app shows them under About. They have to go with it wherever it goes. */
val copyLicences = tasks.register<Sync>("copyLicences") {
    from("$rootDir/NOTICE.md", "$rootDir/LICENSE", "$rootDir/THIRD_PARTY_NOTICES.md")
    into(layout.buildDirectory.dir("generated/licences/tawa"))
}

kotlin {
    android {
        namespace = "hu.repassylaszlo.tawa.shared"
        compileSdk {
            version = release(37)
        }
        minSdk = 31
        androidResources {
            enable = true
        }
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
        val jvmCommonMain = create("jvmCommonMain") { dependsOn(commonMain.get()) }
        androidMain.get().dependsOn(jvmCommonMain)
        getByName("desktopMain").dependsOn(jvmCommonMain)

        commonMain {
            kotlin.srcDir(generateTexts.map { it.commonDirectory })
            kotlin.srcDir(generateRelayUrl)
            kotlin.srcDir(generateBuiltFrom)
            resources.srcDir(files(layout.buildDirectory.dir("generated/licences")).builtBy(copyLicences))
        }
        androidMain {
            kotlin.srcDir(generateTexts.map { it.androidDirectory })
        }
        getByName("desktopMain") {
            resources.srcDir(copyDesktopResources)
        }
        commonMain.dependencies {
            api(project(":domain"))
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            implementation(libs.compose.mp.material3)
            implementation(libs.compose.mp.material.icons.core)
            api(libs.lifecycle.mp.viewmodel.compose)
            implementation(libs.lifecycle.mp.runtime.compose)
            api(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            api(libs.androidx.room.runtime)
            // Only the annotations: the Android app still injects these classes with Hilt.
            implementation(libs.javax.inject)
            implementation(libs.okhttp)
            implementation(libs.zxing.core)
            implementation(libs.cryptography.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.cryptography.provider.optimal)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
        }
        getByName("jvmCommonMain").dependencies {
            implementation(libs.ktor.client.cio)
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
    setSource(files("src/commonMain/kotlin", "src/jvmCommonMain/kotlin", "src/androidMain/kotlin", "src/desktopMain/kotlin"))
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
