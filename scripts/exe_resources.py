"""Replaces resources of a Windows exe, for example its icon, on any system.

It writes the resource section anew. Only the relocations may come after that section, as in the exe of jpackage: they
are moved when the size of the section changes. Anything else is refused."""
import struct

RESOURCES = 2
SIGNATURE = 4
RELOCATIONS = 5
SUBFOLDER = 0x80000000


def aligned(size, unit):
    return -(-size // unit) * unit


def padded(content, unit):
    return content + bytes(-len(content) % unit)


class Section:
    """One row of the section table, with its content."""
    LAYOUT = "<8s6I2HI"
    SIZE = struct.calcsize(LAYOUT)

    def __init__(self, data, offset):
        (self.name, self.virtual_size, self.address, self.raw_size, self.raw_offset,
         *self.rest) = struct.unpack_from(self.LAYOUT, data, offset)
        self.content = bytes(data[self.raw_offset:self.raw_offset + self.raw_size])

    def header(self):
        return struct.pack(self.LAYOUT, self.name, self.virtual_size, self.address, self.raw_size, self.raw_offset,
                           *self.rest)


class Exe:
    """The parts of a 64-bit exe that change with its resources."""

    def __init__(self, data):
        self.pe = struct.unpack_from("<I", data, 0x3C)[0]
        if data[:2] != b"MZ" or data[self.pe:self.pe + 4] != b"PE\0\0":
            raise ValueError("Not a Windows exe.")
        count, _, symbols, _, optional_size = struct.unpack_from("<H3IH", data, self.pe + 6)
        self.optional = self.pe + 24
        if struct.unpack_from("<H", data, self.optional)[0] != 0x20B or symbols:
            raise ValueError("Only a 64-bit exe without debug symbols can be changed.")
        self.section_unit, self.file_unit = struct.unpack_from("<2I", data, self.optional + 32)
        self.table = self.optional + optional_size
        self.sections = [Section(data, self.table + i * Section.SIZE) for i in range(count)]
        self.head = bytearray(data[:min(section.raw_offset for section in self.sections if section.raw_size)])
        end = max(section.raw_offset + section.raw_size for section in self.sections)
        signature, signature_size = self.directory(SIGNATURE)
        signed_end = aligned(signature + signature_size, 8) if signature == aligned(end, 8) else end
        if len(data) > signed_end:
            raise ValueError("There is something after the sections of the exe.")
        address = self.directory(RESOURCES)[0]
        self.resources = next(section for section in self.sections if section.address == address)
        self.after = [section for section in self.sections if section.address > address]
        if [section.address for section in self.after] not in ([], [self.directory(RELOCATIONS)[0]]):
            raise ValueError("Only the relocations may come after the resources.")

    def directory(self, number):
        """The address and the size of one of the data directories."""
        return struct.unpack_from("<2I", self.head, self.optional + 112 + 8 * number)

    def set_directory(self, number, address, size):
        struct.pack_into("<2I", self.head, self.optional + 112 + 8 * number, address, size)

    def with_resources(self, content):
        """The whole file with this resource section."""
        section = self.resources
        section.virtual_size = len(content)
        section.content = padded(content, self.file_unit)
        self.set_directory(RESOURCES, section.address, len(content))
        self.set_directory(SIGNATURE, 0, 0)  # The signature of the original would not be valid.
        address = section.address + aligned(len(content), self.section_unit)
        for moved in self.after:
            self.set_directory(RELOCATIONS, address, self.directory(RELOCATIONS)[1])
            moved.address = address
            address += aligned(moved.virtual_size, self.section_unit)
        before = sum(part.raw_size for part in self.sections)
        body = bytearray()
        for part in sorted(self.sections, key=lambda each: each.address):
            part.raw_size = len(part.content)
            if part.raw_size:
                part.raw_offset = len(self.head) + len(body)
            body += part.content
        for i, part in enumerate(self.sections):
            struct.pack_into(f"{Section.SIZE}s", self.head, self.table + i * Section.SIZE, part.header())
        initialized = struct.unpack_from("<I", self.head, self.optional + 8)[0]
        after = sum(part.raw_size for part in self.sections)
        struct.pack_into("<I", self.head, self.optional + 8, initialized + after - before)
        struct.pack_into("<I", self.head, self.optional + 56, address)
        struct.pack_into("<I", self.head, self.optional + 64, 0)
        data = self.head + body
        struct.pack_into("<I", data, self.optional + 64, checksum(data))
        return bytes(data)


def checksum(data):
    """The checksum in the header, which is counted with 0 in its own place."""
    total = sum(struct.unpack(f"<{(len(data) + 1) // 2}H", padded(bytes(data), 2)))
    while total > 0xFFFF:
        total = (total & 0xFFFF) + (total >> 16)
    return total + len(data)


def read_tree(section, address):
    """The resources of a section as {(kind, name, language): (content, code page)}; a name is a number or a text."""
    found = {}

    def name_of(value):
        if not value & SUBFOLDER:
            return value
        start = value & ~SUBFOLDER
        length = struct.unpack_from("<H", section, start)[0]
        return section[start + 2:start + 2 + 2 * length].decode("utf-16-le")

    def read(folder, path):
        named, numbered = struct.unpack_from("<2H", section, folder + 12)
        for i in range(named + numbered):
            name, target = struct.unpack_from("<2I", section, folder + 16 + 8 * i)
            here = (*path, name_of(name))
            if target & SUBFOLDER:
                read(target & ~SUBFOLDER, here)
            else:
                start, size, code_page = struct.unpack_from("<3I", section, target)
                found[here] = (section[start - address:start - address + size], code_page)

    read(0, ())
    return found


def write_tree(resources, address):
    """The content of the section: the folders, the places of the contents, the names, then the contents."""
    def order(name):
        return (0, name, 0) if isinstance(name, str) else (1, "", name)

    tree = {}
    for (kind, name, language), content in resources.items():
        tree.setdefault(kind, {}).setdefault(name, {})[language] = content
    folders = [tree]
    for folder in folders:  # Grows meanwhile: all of one level come before the next.
        folders += [folder[name] for name in sorted(folder, key=order) if isinstance(folder[name], dict)]
    starts, places_start = {}, 0
    for folder in folders:
        starts[id(folder)] = places_start
        places_start += 16 + 8 * len(folder)
    texts_start = places_start + 16 * len(resources)
    texts, text_starts = bytearray(), {}
    for name in sorted({name for folder in folders for name in folder if isinstance(name, str)}):
        text_starts[name] = texts_start + len(texts)
        texts += struct.pack("<H", len(name.encode("utf-16-le")) // 2) + name.encode("utf-16-le")
    contents_start = aligned(texts_start + len(texts), 8)

    table, places, contents = bytearray(), bytearray(), bytearray()
    for folder in folders:
        named = sum(isinstance(name, str) for name in folder)
        table += struct.pack("<2I4H", 0, 0, 0, 0, named, len(folder) - named)
        for name in sorted(folder, key=order):
            key = text_starts[name] | SUBFOLDER if isinstance(name, str) else name
            child = folder[name]
            if isinstance(child, dict):
                table += struct.pack("<2I", key, starts[id(child)] | SUBFOLDER)
            else:
                content, code_page = child
                table += struct.pack("<2I", key, places_start + len(places))
                places += struct.pack("<4I", address + contents_start + len(contents), len(content), code_page, 0)
                contents += padded(content, 8)
    return padded(bytes(table + places + texts), 8) + bytes(contents)


def read_resources(path):
    exe = Exe(path.read_bytes())
    return read_tree(exe.resources.content, exe.resources.address)


def replace_resources(path, new):
    """Puts the new {(kind, name, language): content} resources in place of all of the same kinds."""
    exe = Exe(path.read_bytes())
    address = exe.resources.address
    kinds = {kind for kind, _, _ in new}
    resources = {key: value for key, value in read_tree(exe.resources.content, address).items() if key[0] not in kinds}
    resources |= {key: (content, 0) for key, content in new.items()}
    path.write_bytes(exe.with_resources(write_tree(resources, address)))
