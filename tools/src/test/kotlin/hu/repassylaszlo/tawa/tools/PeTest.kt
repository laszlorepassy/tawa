package hu.repassylaszlo.tawa.tools

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class PeTest {
    @Test
    fun resourcesReadBackAsTheyWereWritten() {
        val address = 0x3000L
        val resources: Map<Key, Leaf> = linkedMapOf(
            key(Name.Id(3), Name.Id(1), Name.Id(1033)) to Leaf(byteArrayOf(1, 2, 3), 0),
            key(Name.Id(16), Name.Id(1), Name.Id(1033)) to Leaf(ByteArray(52) { it.toByte() }, 0),
            key(Name.Text("STRINGS"), Name.Text("alpha"), Name.Id(1033)) to Leaf(byteArrayOf(9), 1200),
            key(Name.Text("STRINGS"), Name.Text("beta"), Name.Id(1033)) to Leaf(byteArrayOf(8, 7), 1200),
        )
        val section = writeTree(resources, address)
        val read = readTree(section, address)
        assertEquals(resources.keys, read.keys)
        for ((key, leaf) in resources) {
            assertContentEquals(leaf.content, read.getValue(key).content)
            assertEquals(leaf.codePage, read.getValue(key).codePage)
        }
    }

    private fun key(kind: Name, name: Name, language: Name): Key = Triple(kind, name, language)

    @Test
    fun versionBlockHasItsLengthsInItsHeader() {
        val block = versionBlock("Tawa", text = "2026-12-27")
        // The length of the block, the length of its text in characters with the zero, and the type: a text.
        assertEquals(block.size, (block[0].toInt() and 0xFF) or ((block[1].toInt() and 0xFF) shl 8))
        assertEquals(11, (block[2].toInt() and 0xFF) or ((block[3].toInt() and 0xFF) shl 8))
        assertEquals(1, (block[4].toInt() and 0xFF) or ((block[5].toInt() and 0xFF) shl 8))
    }
}
