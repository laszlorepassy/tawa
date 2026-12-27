package hu.repassylaszlo.tawa.tools

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.IdentityHashMap

// Puts the icon and the name and version of the app in place of those of Java's launcher, in a 64-bit Windows exe.
// jpackage cannot do it on Linux, where the app is made: see docker/windows/app.sh.

private const val RT_ICON = 3L
private const val RT_GROUP_ICON = 14L
private const val RT_VERSION = 16L
private const val ENGLISH_US = 1033L
private const val UTF16 = 1200
private const val RESOURCES = 2
private const val SIGNATURE = 4
private const val RELOCATIONS = 5
private const val SUBFOLDER = 0x80000000L
private const val SECTION_SIZE = 40

/** A name of a resource: a number, or a text. */
internal sealed interface Name {
    data class Id(val value: Long) : Name
    data class Text(val value: String) : Name
}

/** The kind, the name and the language of a resource. */
internal typealias Key = Triple<Name, Name, Name>

private fun key(kind: Long, name: Long, language: Long) = Triple(Name.Id(kind), Name.Id(name), Name.Id(language))

/** What a resource holds, and its code page. */
internal class Leaf(val content: ByteArray, val codePage: Long)

/** Puts the icon of [ico] in [exe] in place of Java's. */
fun setIcon(exe: File, ico: File) {
    val data = ico.readBytes()
    val count = data.u16(4)
    val icons = LinkedHashMap<Key, ByteArray>()
    var group = le16(0) + le16(1) + le16(count)
    for (number in 1..count) {
        // The entry of the icon file: its first 12 bytes go into the group, and the offset of the image is not needed.
        val at = 6 + 16 * (number - 1)
        val size = data.u32(at + 8)
        val offset = data.u32(at + 12)
        icons[key(RT_ICON, number.toLong(), ENGLISH_US)] = data.copyOfRange(offset.toInt(), (offset + size).toInt())
        group += data.copyOfRange(at, at + 12) + le16(number)
    }
    replaceResources(exe, icons + (key(RT_GROUP_ICON, 1, ENGLISH_US) to group))
}

/** Puts the name and the version of the app in [exe] in place of Java's: Windows shows these. */
fun setVersionInfo(exe: File, version: String) {
    val texts = linkedMapOf(
        "CompanyName" to "Répássy László",
        "FileDescription" to "Tawa",
        "FileVersion" to version,
        "InternalName" to "Tawa",
        "LegalCopyright" to "Copyright © 2026 Laszlo Repassy",
        "OriginalFilename" to "Tawa.exe",
        "ProductName" to "Tawa",
        "ProductVersion" to version,
    )
    val (year, month, day) = version.split("-").map { it.toLong() }
    val first = (year shl 16) or month
    val second = day shl 16
    // VS_FIXEDFILEINFO: signature, structure version, file and product version, flags, Windows (NT), application.
    val fixed = listOf(0xFEEF04BDL, 0x10000L, first, second, first, second, 0x3FL, 0L, 0x40004L, 1L, 0L, 0L, 0L)
        .fold(ByteArray(0)) { all, value -> all + le32(value) }
    val strings = versionBlock("StringFileInfo", children = listOf(
        versionBlock("%04x%04x".format(ENGLISH_US, UTF16), children = texts.map { (key, value) ->
            versionBlock(key, text = value)
        }),
    ))
    val languages = versionBlock("VarFileInfo", children = listOf(
        versionBlock("Translation", bytes = le16(ENGLISH_US.toInt()) + le16(UTF16)),
    ))
    val info = versionBlock("VS_VERSION_INFO", bytes = fixed, children = listOf(strings, languages))
    replaceResources(exe, mapOf(key(RT_VERSION, 1, ENGLISH_US) to info))
}

/**
 * A block of the version info: its length, the length of its value, whether the value is a text, its key, its value
 * and its children, each on a boundary of 4 bytes.
 */
internal fun versionBlock(
    key: String,
    text: String? = null,
    bytes: ByteArray = ByteArray(0),
    children: List<ByteArray> = emptyList(),
): ByteArray {
    val content = if (text != null) (text + "\u0000").toByteArray(Charsets.UTF_16LE) else bytes
    // The length of a text is counted in characters.
    val length = if (text != null) content.size / 2 else content.size
    var body = padded(ByteArray(6) + (key + "\u0000").toByteArray(Charsets.UTF_16LE), 4) + content
    for (child in children) body = padded(body, 4) + child
    return le16(body.size) + le16(length) + le16(if (text != null) 1 else 0) + body.copyOfRange(6, body.size)
}

/** Replaces the resources of the kinds in [new] of [file]; the others stay. */
private fun replaceResources(file: File, new: Map<Key, ByteArray>) {
    val exe = Exe(file.readBytes())
    val address = exe.resources.address
    val kinds = new.keys.map { it.first }.toSet()
    val resources = readTree(exe.resources.content, address).filterKeys { it.first !in kinds }.toMutableMap()
    for ((key, content) in new) resources[key] = Leaf(content, 0)
    file.writeBytes(exe.withResources(writeTree(resources, address)))
}

/** The parts of a 64-bit exe that change with its resources. */
private class Exe(data: ByteArray) {
    private val optional: Int
    private val table: Int
    private val sectionUnit: Long
    private val fileUnit: Long
    private val sections: List<Section>
    private val head: ByteArray
    val resources: Section
    private val after: List<Section>

    init {
        require(data.size >= 0x40 && data[0] == 'M'.code.toByte() && data[1] == 'Z'.code.toByte()) {
            "Not a Windows exe."
        }
        val pe = data.u32(0x3C).toInt()
        require(data.copyOfRange(pe, pe + 4).contentEquals(byteArrayOf('P'.code.toByte(), 'E'.code.toByte(), 0, 0))) {
            "Not a Windows exe."
        }
        val count = data.u16(pe + 6)
        val symbols = data.u32(pe + 12)
        val optionalSize = data.u16(pe + 20)
        optional = pe + 24
        require(data.u16(optional) == 0x20B && symbols == 0L) {
            "Only a 64-bit exe without debug symbols can be changed."
        }
        sectionUnit = data.u32(optional + 32)
        fileUnit = data.u32(optional + 36)
        table = optional + optionalSize
        sections = (0 until count).map { readSection(data, table + it * SECTION_SIZE) }
        head = data.copyOf(sections.filter { it.rawSize != 0L }.minOf { it.rawOffset }.toInt())
        val end = sections.maxOf { it.rawOffset + it.rawSize }
        val signature = directory(SIGNATURE)
        val signedEnd = if (signature.first == alignedTo(end, 8)) alignedTo(signature.first + signature.second, 8) else end
        require(data.size <= signedEnd) { "There is something after the sections of the exe." }
        val resourcesAddress = directory(RESOURCES).first
        resources = sections.first { it.address == resourcesAddress }
        after = sections.filter { it.address > resourcesAddress }
        val afterAddresses = after.map { it.address }
        require(afterAddresses.isEmpty() || afterAddresses == listOf(directory(RELOCATIONS).first)) {
            "Only the relocations may come after the resources."
        }
    }

    /** The address and the size of one of the data directories. */
    private fun directory(number: Int): Pair<Long, Long> {
        val at = optional + 112 + 8 * number
        return head.u32(at) to head.u32(at + 4)
    }

    private fun setDirectory(number: Int, address: Long, size: Long) {
        val at = optional + 112 + 8 * number
        head.put32(at, address)
        head.put32(at + 4, size)
    }

    /** The whole file with this resource section. */
    fun withResources(content: ByteArray): ByteArray {
        val section = resources
        section.virtualSize = content.size.toLong()
        section.content = padded(content, fileUnit.toInt())
        setDirectory(RESOURCES, section.address, content.size.toLong())
        setDirectory(SIGNATURE, 0, 0) // The signature of the original would not be valid.
        var address = section.address + alignedTo(content.size.toLong(), sectionUnit)
        for (moved in after) {
            setDirectory(RELOCATIONS, address, directory(RELOCATIONS).second)
            moved.address = address
            address += alignedTo(moved.virtualSize, sectionUnit)
        }
        val before = sections.sumOf { it.rawSize }
        val body = ByteArrayOutputStream()
        for (part in sections.sortedBy { it.address }) {
            part.rawSize = part.content.size.toLong()
            if (part.rawSize != 0L) part.rawOffset = (head.size + body.size()).toLong()
            body.write(part.content)
        }
        for ((i, part) in sections.withIndex()) part.header().copyInto(head, table + i * SECTION_SIZE)
        val initialized = head.u32(optional + 8)
        val afterSize = sections.sumOf { it.rawSize }
        head.put32(optional + 8, initialized + afterSize - before)
        head.put32(optional + 56, address)
        head.put32(optional + 64, 0)
        val data = head + body.toByteArray()
        data.put32(optional + 64, checksum(data))
        return data
    }

    private fun readSection(data: ByteArray, at: Int): Section {
        val rawOffset = data.u32(at + 20)
        val rawSize = data.u32(at + 16)
        return Section(
            name = data.copyOfRange(at, at + 8),
            virtualSize = data.u32(at + 8),
            address = data.u32(at + 12),
            rawSize = rawSize,
            rawOffset = rawOffset,
            tail = data.copyOfRange(at + 24, at + SECTION_SIZE),
            content = data.copyOfRange(rawOffset.toInt(), (rawOffset + rawSize).toInt()),
        )
    }
}

/** One row of the section table, with its content. */
private class Section(
    val name: ByteArray,
    var virtualSize: Long,
    var address: Long,
    var rawSize: Long,
    var rawOffset: Long,
    // The pointers and counts of the relocations and the line numbers, and the characteristics: kept as they are.
    val tail: ByteArray,
    var content: ByteArray,
) {
    fun header(): ByteArray {
        val header = ByteArray(SECTION_SIZE)
        name.copyInto(header, 0)
        header.put32(8, virtualSize)
        header.put32(12, address)
        header.put32(16, rawSize)
        header.put32(20, rawOffset)
        tail.copyInto(header, 24)
        return header
    }
}

/** The checksum in the header, which is counted with 0 in its own place. */
private fun checksum(data: ByteArray): Long {
    val words = padded(data, 2)
    var total = 0L
    for (i in words.indices step 2) total += words.u16(i)
    while (total > 0xFFFF) total = (total and 0xFFFF) + (total shr 16)
    return total + data.size
}

/** The resources of a section, by their keys; [address] is where the section is in the exe. */
internal fun readTree(section: ByteArray, address: Long): Map<Key, Leaf> {
    val found = LinkedHashMap<Key, Leaf>()

    fun nameOf(value: Long): Name {
        if (value and SUBFOLDER == 0L) return Name.Id(value)
        val start = (value and SUBFOLDER.inv()).toInt()
        val length = section.u16(start)
        return Name.Text(String(section, start + 2, 2 * length, Charsets.UTF_16LE))
    }

    fun read(folder: Int, path: List<Name>) {
        val named = section.u16(folder + 12)
        val numbered = section.u16(folder + 14)
        for (i in 0 until named + numbered) {
            val entry = folder + 16 + 8 * i
            val name = section.u32(entry)
            val target = section.u32(entry + 4)
            val here = path + nameOf(name)
            if (target and SUBFOLDER != 0L) {
                read((target and SUBFOLDER.inv()).toInt(), here)
            } else {
                val at = target.toInt()
                val start = section.u32(at)
                val size = section.u32(at + 4)
                val codePage = section.u32(at + 8)
                val content = section.copyOfRange((start - address).toInt(), (start - address + size).toInt())
                found[Triple(here[0], here[1], here[2])] = Leaf(content, codePage)
            }
        }
    }

    read(0, emptyList())
    return found
}

private val byName = Comparator<Name> { a, b ->
    when {
        a is Name.Text && b is Name.Text -> a.value.compareTo(b.value)
        a is Name.Text -> -1
        b is Name.Text -> 1
        else -> (a as Name.Id).value.compareTo((b as Name.Id).value)
    }
}

private class Folder {
    val entries = HashMap<Name, Any>()
}

/** The content of the section: the folders, the places of the contents, the names, then the contents. */
internal fun writeTree(resources: Map<Key, Leaf>, address: Long): ByteArray {
    val root = Folder()
    for ((key, leaf) in resources) {
        val byKind = root.entries.getOrPut(key.first) { Folder() } as Folder
        val byNameFolder = byKind.entries.getOrPut(key.second) { Folder() } as Folder
        byNameFolder.entries[key.third] = leaf
    }
    val folders = mutableListOf(root)
    var next = 0
    while (next < folders.size) {
        val folder = folders[next++]
        folders += folder.entries.keys.sortedWith(byName).mapNotNull { folder.entries[it] as? Folder }
    }
    val starts = IdentityHashMap<Folder, Long>()
    var placesStart = 0L
    for (folder in folders) {
        starts[folder] = placesStart
        placesStart += 16 + 8L * folder.entries.size
    }
    val textsStart = placesStart + 16L * resources.size
    val texts = ByteArrayOutputStream()
    val textStarts = HashMap<String, Long>()
    val names = folders.flatMap { it.entries.keys }.filterIsInstance<Name.Text>().map { it.value }.toSortedSet()
    for (name in names) {
        textStarts[name] = textsStart + texts.size()
        val utf16 = name.toByteArray(Charsets.UTF_16LE)
        texts.write(le16(utf16.size / 2))
        texts.write(utf16)
    }
    val contentsStart = alignedTo(textsStart + texts.size(), 8)

    val table = ByteArrayOutputStream()
    val places = ByteArrayOutputStream()
    val contents = ByteArrayOutputStream()
    for (folder in folders) {
        val named = folder.entries.keys.count { it is Name.Text }
        // Characteristics, time, version, then the number of named and of numbered entries.
        table.write(le32(0) + le32(0) + le16(0) + le16(0) + le16(named) + le16(folder.entries.size - named))
        for (name in folder.entries.keys.sortedWith(byName)) {
            val entryKey = when (name) {
                is Name.Text -> textStarts.getValue(name.value) or SUBFOLDER
                is Name.Id -> name.value
            }
            when (val child = folder.entries.getValue(name)) {
                is Folder -> table.write(le32(entryKey) + le32((starts[child] ?: 0L) or SUBFOLDER))
                is Leaf -> {
                    table.write(le32(entryKey) + le32(placesStart + places.size()))
                    places.write(le32(address + contentsStart + contents.size()) + le32(child.content.size.toLong()) +
                        le32(child.codePage) + le32(0))
                    contents.write(padded(child.content, 8))
                }
            }
        }
    }
    return padded(table.toByteArray() + places.toByteArray() + texts.toByteArray(), 8) + contents.toByteArray()
}

private fun alignedTo(size: Long, unit: Long): Long = (size + unit - 1) / unit * unit

/** The bytes with zeros after them up to a multiple of [unit]. */
private fun padded(content: ByteArray, unit: Int): ByteArray = content.copyOf(alignedTo(content.size.toLong(), unit.toLong()).toInt())

private fun ByteArray.u16(at: Int): Int = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

private fun ByteArray.u32(at: Int): Long = u16(at).toLong() or (u16(at + 2).toLong() shl 16)

private fun ByteArray.put16(at: Int, value: Int) {
    this[at] = value.toByte()
    this[at + 1] = (value shr 8).toByte()
}

private fun ByteArray.put32(at: Int, value: Long) {
    put16(at, value.toInt() and 0xFFFF)
    put16(at + 2, (value ushr 16).toInt() and 0xFFFF)
}

private fun le16(value: Int): ByteArray = ByteArray(2).also { it.put16(0, value) }

private fun le32(value: Long): ByteArray = ByteArray(4).also { it.put32(0, value) }
