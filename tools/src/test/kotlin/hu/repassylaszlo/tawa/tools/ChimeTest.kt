package hu.repassylaszlo.tawa.tools

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals

class ChimeTest {
    // The files of the app were made by the Python script this replaces, so the same bytes must come out.
    @Test
    fun soundsAreTheSoundsOfTheApp() {
        val folder = createTempDirectory().toFile()
        writeChimes(folder)
        for (name in listOf("chime", "large_bowl", "gong", "temple_bell", "tingsha")) {
            assertContentEquals(
                File("../app/src/main/res/raw/$name.wav").readBytes(),
                File(folder, "$name.wav").readBytes(),
                name,
            )
        }
    }
}
