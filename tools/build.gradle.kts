// The tools of the build that Python did before: the sounds of a sitting and the resources of the Windows exe.
// They run in the build container, see scripts/tool.sh.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

application {
    mainClass.set("hu.repassylaszlo.tawa.tools.MainKt")
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
