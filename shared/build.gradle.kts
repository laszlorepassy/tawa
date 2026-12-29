import java.time.LocalDate
import java.io.File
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
    alias(libs.plugins.room3)
    alias(libs.plugins.detekt)
}

/** Makes the enums [Str] and [Plural] from Android's `strings.xml`, and for Android the ids that belong to them. */
abstract class GenerateTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val english: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val hungarian: RegularFileProperty

    @get:OutputDirectory
    abstract val commonDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val androidDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val english = readTexts(english.get().asFile)
        val hungarian = readTexts(hungarian.get().asFile)
        val enums = listOf("Str" to "string", "Plural" to "plurals").associateWith { (_, tag) ->
            val found = english.root.getElementsByTagName(tag)
            (0 until found.length).map { (found.item(it) as Element).getAttribute("name") }
        }
        val header = "package hu.repassylaszlo.tawa.core.ui.text\n\n"
        commonDirectory.file("TextNames.kt").get().asFile.writeText(
            header + enums.entries.joinToString("\n") { (kind, names) ->
                "enum class ${kind.first} {\n${names.joinToString("") { "    $it,\n" }}}\n"
            },
        )
        // Hungarian falls back on English for what it does not have, as the desktop app's old reader did.
        commonDirectory.file("TextValues.kt").get().asFile.writeText(
            header + "// Made from values/strings.xml and values-hu/strings.xml when the project is built.\n\n" +
                valuesOf("ENGLISH", english.strings, english.plurals) + "\n" +
                valuesOf("HUNGARIAN", english.strings + hungarian.strings, english.plurals + hungarian.plurals),
        )
        androidDirectory.file("TextIds.kt").get().asFile.writeText(
            header + "import hu.repassylaszlo.tawa.shared.R\n\n" + enums.entries.joinToString("\n") { (kind, names) ->
                val (type, tag) = kind
                "val $type.id: Int\n    get() = when (this) {\n" +
                    names.joinToString("") { "        $type.$it -> R.$tag.$it\n" } + "    }\n"
            },
        )
    }

    private class Texts(
        val root: Element,
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>,
    )

    private fun readTexts(file: File): Texts {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        val strings = root.elements("string").associate { it.getAttribute("name") to unescape(it.textContent) }
        val plurals = root.elements("plurals").associate { plural ->
            plural.getAttribute("name") to
                plural.elements("item").associate { it.getAttribute("quantity") to unescape(it.textContent) }
        }
        return Texts(root, strings, plurals)
    }

    private fun Element.elements(tag: String): List<Element> {
        val found = getElementsByTagName(tag)
        return (0 until found.length).map { found.item(it) as Element }
    }

    /** Android's rules: spaces are collapsed and trimmed, and what is meant literally stands after a backslash. */
    private fun unescape(raw: String): String {
        val text = raw.trim().replace(Regex("\\s+"), " ")
        return buildString {
            var i = 0
            while (i < text.length) {
                if (text[i] != '\\' || i + 1 == text.length) {
                    append(text[i++])
                    continue
                }
                when (val escaped = text[i + 1]) {
                    'n' -> append('\n')
                    't' -> append('\t')
                    'u' -> {
                        append(text.substring(i + 2, i + 6).toInt(16).toChar())
                        i += 4
                    }
                    else -> append(escaped)
                }
                i += 2
            }
        }
    }

    /** The values of one language as two maps, by the names of the texts. */
    private fun valuesOf(
        name: String,
        strings: Map<String, String>,
        plurals: Map<String, Map<String, String>>,
    ): String = buildString {
        appendLine("internal val ${name}_STRINGS: Map<String, String> = mapOf(")
        strings.forEach { (key, value) -> appendLine("    ${literal(key)} to ${literal(value)},") }
        appendLine(")")
        appendLine("internal val ${name}_PLURALS: Map<String, Map<String, String>> = mapOf(")
        plurals.forEach { (key, quantities) ->
            appendLine("    ${literal(key)} to mapOf(")
            quantities.forEach { (quantity, value) -> appendLine("        ${literal(quantity)} to ${literal(value)},") }
            appendLine("    ),")
        }
        appendLine(")")
    }

    /** A Kotlin string literal that stands for [text] exactly. */
    private fun literal(text: String): String = buildString {
        append('"')
        for (c in text) {
            when {
                c == '\\' -> append("\\\\")
                c == '"' -> append("\\\"")
                c == '$' -> append("\\\$")
                c == '\n' -> append("\\n")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u" + c.code.toString(16).padStart(4, '0'))
                else -> append(c)
            }
        }
        append('"')
    }
}

val generateTexts = tasks.register<GenerateTexts>("generateTexts") {
    english = layout.projectDirectory.file("src/androidMain/res/values/strings.xml")
    hungarian = layout.projectDirectory.file("src/androidMain/res/values-hu/strings.xml")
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

/** Puts what the app is built from into the code: `TAWA_SOURCE`, made by scripts/lib.sh. */
abstract class GenerateBuiltFrom : DefaultTask() {
    @get:Input
    abstract val source: Property<String>

    @get:Input
    abstract val version: Property<String>

    @get:OutputDirectory
    abstract val directory: DirectoryProperty

    @TaskAction
    fun generate() {
        val text = source.get().replace(Regex("""[\\"$]""")) { "\\${it.value}" }
        directory.file("BuiltFrom.kt").get().asFile.writeText(
            "package hu.repassylaszlo.tawa.core.ui\n\n" +
                "/** The branch and the commit, see [versionLine]. Blank when the build does not know it. */\n" +
                "const val BUILT_FROM = \"$text\"\n\n" +
                "/** The day of the build, or the version it was published as. The web app has no other. */\n" +
                "const val BUILD_VERSION = \"${version.get()}\"\n",
        )
    }
}

val generateBuiltFrom = tasks.register<GenerateBuiltFrom>("generateBuiltFrom") {
    source = providers.environmentVariable("TAWA_SOURCE").orElse("")
    version = providers.gradleProperty("tawaVersionName").orElse(LocalDate.now().toString())
    directory = layout.buildDirectory.dir("generated/builtFrom")
}

/** The desktop app reads the sounds of the Android one from its jar. The texts are in the code now. */
val copyDesktopResources = tasks.register<Sync>("copyDesktopResources") {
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

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    compilerOptions {
        // AppDatabaseConstructor, which Room requires, is an `expect object`: still a beta feature of Kotlin.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        val jvmCommonMain = create("jvmCommonMain") { dependsOn(commonMain.get()) }
        create("jvmCommonTest") { dependsOn(commonTest.get()) }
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
            api(libs.androidx.room3.runtime)
            implementation(libs.qrose)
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
            implementation(libs.okhttp)
            implementation(libs.ktor.client.okhttp)
        }
        getByName("desktopMain").dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
        getByName("wasmJsMain").dependencies {
            implementation(libs.ktor.client.js)
            implementation(libs.androidx.sqlite.web)
        }
        // Common tests use only kotlin.test, so the browser test configuration resolves. JUnit and MockK, which have
        // no browser variant, are for the JVM tests in jvmCommonTest.
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("jvmCommonTest").dependencies {
            implementation(kotlin("test-junit"))
            implementation(libs.junit)
            implementation(libs.mockk)
        }
        getByName("desktopTest").dependsOn(getByName("jvmCommonTest"))
        getByName("androidHostTest").dependsOn(getByName("jvmCommonTest"))
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room3.compiler)
    add("kspDesktop", libs.androidx.room3.compiler)
    add("kspWasmJs", libs.androidx.room3.compiler)
}

room3 {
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
