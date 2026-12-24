import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.w3c.dom.Element

// The Windows and Linux app: the screens and the logic of :shared with a window, a tray icon and reminder pop-ups.
// build_windows.py and build_linux.py pack it with a Java runtime.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

/** Draws the launcher icon of the Android app as `tawa.png` and, in every size Windows wants, `tawa.ico`. */
abstract class DrawIcon : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val foreground: RegularFileProperty

    @get:Input
    abstract val background: Property<String>

    @get:OutputDirectory
    abstract val directory: DirectoryProperty

    @TaskAction
    fun draw() {
        System.setProperty("java.awt.headless", "true")
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(foreground.get().asFile)
        val found = root.getElementsByTagName("path")
        val paths = (0 until found.length).map { found.item(it) as Element }.map {
            Color.decode(it.getAttribute("android:fillColor")) to parse(it.getAttribute("android:pathData"))
        }
        val folder = directory.get().asFile.resolve("tawa").apply { mkdirs() }
        folder.resolve("tawa.png").writeBytes(png(paths, 256))
        val images = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256).map { it to png(paths, it) }
        val out = ByteBuffer.allocate(6 + images.sumOf { 16 + it.second.size }).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(0).putShort(1).putShort(images.size.toShort())
        var offset = 6 + 16 * images.size
        images.forEach { (size, bytes) ->
            // 0 stands for 256.
            out.put(size.toByte()).put(size.toByte()).putShort(0).putShort(1).putShort(32)
            out.putInt(bytes.size).putInt(offset)
            offset += bytes.size
        }
        images.forEach { out.put(it.second) }
        folder.resolve("tawa.ico").writeBytes(out.array())
    }

    private fun png(paths: List<Pair<Color, Path2D>>, size: Int): ByteArray {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        val edge = size.toDouble()
        graphics.color = Color.decode(background.get())
        graphics.fill(RoundRectangle2D.Double(0.0, 0.0, edge, edge, edge * 0.4, edge * 0.4))
        // The outer part of Android's 108 units is only there for its masks.
        val shown = 74.0
        graphics.transform(AffineTransform.getScaleInstance(edge / shown, edge / shown))
        graphics.translate((shown - 108) / 2, (shown - 108) / 2)
        paths.forEach { (color, path) ->
            graphics.color = color
            graphics.fill(path)
        }
        graphics.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    /** Only what the icon uses: absolute M, L, C and Z, and one circle in the centre, of two arcs. */
    private fun parse(data: String): Path2D {
        val path = Path2D.Double()
        val tokens = Regex("[A-Za-z]|-?[0-9.]+").findAll(data).map { it.value }.toList()
        var i = 0
        fun number() = tokens[i++].toDouble()
        while (i < tokens.size) {
            when (val command = tokens[i++]) {
                "M" -> path.moveTo(number(), number())
                "L" -> path.lineTo(number(), number())
                "C" -> path.curveTo(number(), number(), number(), number(), number(), number())
                "Z" -> path.closePath()
                "A" -> {
                    val radius = number()
                    i += 6
                    path.append(Ellipse2D.Double(54 - radius, 54 - radius, radius * 2, radius * 2), false)
                }
                else -> error("$command is not known")
            }
        }
        return path
    }
}

val drawIcon = tasks.register<DrawIcon>("drawIcon") {
    val resources = rootProject.layout.projectDirectory.dir("app/src/main/res")
    foreground = resources.file("drawable/ic_launcher_foreground.xml")
    background = providers.fileContents(resources.file("values/ic_launcher_background.xml")).asText.map { text ->
        checkNotNull(Regex("#[0-9A-F]{6}").find(text)).value
    }
    directory = layout.buildDirectory.dir("generated/icon")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

java {
    targetCompatibility = JavaVersion.VERSION_21
}

sourceSets.main {
    resources.srcDir(drawIcon)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.compose.mp.runtime)
    implementation(libs.compose.mp.foundation)
    implementation(libs.compose.mp.ui)
    implementation(libs.compose.mp.material3)
    implementation(libs.compose.mp.material.icons.core)
    implementation(libs.compose.mp.desktop.windows)
    implementation(libs.kotlinx.coroutines.core)
    // Dispatchers.Main, which the ViewModels run on.
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.jna.platform)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    // The tests run on the Linux of the container, with a real database and real drawing.
    testImplementation(libs.compose.mp.ui.test)
    testImplementation(libs.compose.mp.desktop.linux)
    testImplementation(libs.androidx.sqlite.bundled)
    testImplementation(libs.zxing.core)
    // The relay of the sync tests.
    testImplementation(libs.okhttp.mockwebserver)
}

tasks.test {
    systemProperty("java.awt.headless", "true")
    systemProperty("tawa.screens", layout.buildDirectory.dir("screens").get().asFile.path)
}

/** The libraries of the Windows app, but for the ones that draw on Windows. */
val linuxClasspath: Configuration by configurations.creating {
    val windows = configurations.runtimeClasspath.get()
    extendsFrom(*windows.extendsFrom.toTypedArray())
    attributes { addAllLater(windows.attributes) }
    exclude("org.jetbrains.compose.desktop", "desktop-jvm-windows-x64")
    exclude("org.jetbrains.skiko", "skiko-awt-runtime-windows-x64")
    isCanBeConsumed = false
}

dependencies {
    linuxClasspath(libs.compose.mp.desktop.linux)
}

/** The jars of the app and the licences. */
fun Sync.appFiles(classpath: Provider<Configuration>) {
    into("app") {
        from(tasks.jar)
        from(classpath)
        // Google's and JetBrains' libraries have jars of the same name. In Gradle's cache the folder of the version is
        // in that of the module, and that is in that of the group.
        eachFile {
            if ("files-2.1" in file.path) name = "${file.parentFile.parentFile.parentFile.parentFile.name}.$name"
        }
    }
    // Windows opens a .txt by a double click. Those of the Java runtime are in its own `legal` folder.
    from(listOf("$rootDir/NOTICE.md", "$rootDir/LICENSE", "$rootDir/THIRD_PARTY_NOTICES.md")) {
        rename { "${it.substringBefore('.')}.txt" }
    }
}

/** Everything of the app but its Java runtime and its exe. */
tasks.register<Sync>("windowsFiles") {
    appFiles(configurations.runtimeClasspath)
    from(drawIcon.map { it.directory.file("tawa/tawa.ico") })
    into(layout.buildDirectory.dir("windows"))
}

/** Everything of the AppImage but its Java runtime and what docker/linux adds. */
tasks.register<Sync>("linuxFiles") {
    appFiles(provider { linuxClasspath })
    from(drawIcon.map { it.directory.file("tawa/tawa.png") })
    into(layout.buildDirectory.dir("linux"))
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "21" }
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach { jvmTarget = "21" }
