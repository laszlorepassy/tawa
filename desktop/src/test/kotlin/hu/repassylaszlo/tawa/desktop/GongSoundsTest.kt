package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.reminding.GongSound
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GongSoundsTest {
    @Test
    fun `every sound that can be chosen is in the app and can be read`() {
        for (sound in GongSound.entries) {
            val file = assertNotNull(Gong::class.java.getResource("/tawa/${sound.file}.wav"), sound.file)
            AudioSystem.getAudioInputStream(file).use { assertTrue(it.frameLength > it.format.frameRate, sound.file) }
        }
    }
}
