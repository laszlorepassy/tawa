package hu.repassylaszlo.tawa.tools

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder.LITTLE_ENDIAN
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

// Synthesizes the sounds a sitting can begin and end with, as 16-bit mono WAV files: see GongSound.kt in the app.
private const val RATE = 22050

private class Partial(
    // Of the base; those of a bowl or a gong are not whole numbers.
    val multiple: Double,
    val loudness: Double,
    // The seconds in which it falls to about a third.
    val decay: Double,
    // The slow beat, in Hz, of the two close tones it is made of.
    val beat: Double,
    // The seconds in which it swells up after the stroke.
    val swell: Double = 0.0,
)

private class Sound(
    val base: Double,
    val seconds: Double,
    // The softness of the stroke, in seconds.
    val attack: Double,
    val partials: List<Partial>,
    val fadeOut: Double = 0.6,
    val peak: Double = 0.8,
)

private val SOUNDS: Map<String, Sound> = linkedMapOf(
    // A small singing bowl.
    "chime" to Sound(330.0, 5.5, 0.012, listOf(
        Partial(1.0, 1.0, 1.9, 0.7),
        Partial(2.76, 0.55, 1.2, 1.1),
        Partial(5.18, 0.22, 0.6, 1.7),
        Partial(8.16, 0.08, 0.25, 0.0),
    )),
    // A large, deep singing bowl. The second partial is loud, as a phone hardly gives the first.
    "large_bowl" to Sound(131.0, 8.0, 0.03, listOf(
        Partial(1.0, 1.0, 3.6, 0.45),
        Partial(2.71, 0.75, 2.8, 0.8),
        Partial(5.05, 0.25, 1.4, 1.2),
        Partial(7.9, 0.07, 0.6, 1.6),
    ), fadeOut = 1.2),
    // A gong: many partials close to each other, the high ones swelling up after the stroke.
    "gong" to Sound(98.0, 8.0, 0.008, listOf(
        Partial(1.0, 0.8, 3.2, 0.5),
        Partial(1.52, 0.7, 2.8, 0.9),
        Partial(2.03, 0.8, 2.6, 1.3),
        Partial(2.68, 0.7, 2.3, 1.9, 0.08),
        Partial(3.41, 0.65, 2.0, 2.3, 0.15),
        Partial(4.27, 0.6, 1.8, 2.9, 0.22),
        Partial(5.36, 0.5, 1.5, 3.7, 0.3),
        Partial(6.61, 0.45, 1.3, 4.3, 0.36),
        Partial(8.23, 0.35, 1.1, 5.3, 0.4),
        Partial(10.4, 0.28, 0.9, 6.1, 0.42),
        Partial(13.1, 0.2, 0.7, 7.3, 0.42),
        Partial(16.7, 0.13, 0.55, 8.9, 0.4),
    ), fadeOut = 1.2),
    // A cast bell: hum, prime, minor third, fifth, octave and what is above them.
    "temple_bell" to Sound(440.0, 6.5, 0.003, listOf(
        Partial(0.5, 0.5, 3.2, 0.4),
        Partial(1.0, 0.7, 1.9, 0.6),
        Partial(1.2, 0.6, 1.6, 0.8),
        Partial(1.5, 0.3, 1.0, 0.0),
        Partial(2.0, 0.8, 1.3, 0.9),
        Partial(2.52, 0.25, 0.7, 0.0),
        Partial(3.01, 0.35, 0.6, 1.3),
        Partial(4.17, 0.25, 0.4, 0.0),
        Partial(5.43, 0.15, 0.25, 0.0),
    ), fadeOut = 1.0),
    // Tingsha: two small cymbals struck together, high, and beating quickly as the two are not quite alike.
    "tingsha" to Sound(2093.0, 5.0, 0.002, listOf(
        Partial(1.0, 1.0, 1.5, 5.5),
        Partial(1.52, 0.2, 0.7, 7.0),
        Partial(2.69, 0.4, 0.6, 9.0),
        Partial(4.13, 0.15, 0.2, 0.0),
    ), peak = 0.6),
)

/** Writes the five sounds into [folder], as chime.wav, gong.wav and so on. */
fun writeChimes(folder: File) {
    for ((name, sound) in SOUNDS) {
        val target = File(folder, "$name.wav")
        target.writeBytes(wav(synthesize(sound)))
        println(target)
    }
}

/** The stroke at the start, and silence reached without a click at the end. */
private fun loudness(sound: Sound, time: Double): Double =
    minOf(1.0, time / sound.attack, (sound.seconds - time) / sound.fadeOut)

private fun sample(sound: Sound, time: Double): Double {
    var total = 0.0
    for (partial in sound.partials) {
        val tone = 2 * PI * sound.base * partial.multiple * time
        val pair = 0.65 * sin(tone) + 0.35 * sin(tone + 2 * PI * partial.beat * time)
        val value = partial.loudness * exp(-time / partial.decay) * pair
        total += if (partial.swell != 0.0) value * (1 - exp(-time / partial.swell)) else value
    }
    return total * loudness(sound, time)
}

private fun synthesize(sound: Sound): ShortArray {
    val samples = DoubleArray((RATE * sound.seconds).toInt()) { n -> sample(sound, n.toDouble() / RATE) }
    val scale = sound.peak * 32767 / samples.maxOf { abs(it) }
    // Math.rint rounds halves to the even number, as Python's round does.
    return ShortArray(samples.size) { Math.rint(samples[it] * scale).toInt().toShort() }
}

/** The same file as Python's wave module wrote: a 44-byte header, then the samples. */
private fun wav(samples: ShortArray): ByteArray {
    val dataSize = samples.size * 2
    val bytes = ByteBuffer.allocate(44 + dataSize).order(LITTLE_ENDIAN)
    bytes.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVE".toByteArray())
    bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE)
    bytes.putInt(RATE * 2).putShort(2).putShort(16)
    bytes.put("data".toByteArray()).putInt(dataSize)
    for (sample in samples) bytes.putShort(sample)
    return bytes.array()
}
