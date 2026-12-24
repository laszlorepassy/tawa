"""Builds the Windows app in Docker (WSL Debian), without installing anything on Windows.

Makes out/windows/Tawa, a folder that runs from anywhere (Tawa.exe), and out/windows/Tawa-setup.exe, its installer."""
import ctypes
import datetime
import struct
import subprocess
import sys
from ctypes import wintypes
from pathlib import Path

from build_source import source_env

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "out" / "windows"
RT_ICON = 3
RT_GROUP_ICON = 14
RT_VERSION = 16
ENGLISH_US = 1033
UTF16 = 1200


def docker(step, version, build_time=""):
    command = ["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--",
               *source_env(), "sh", "docker/windows/run.sh", step, version, build_time]
    subprocess.run(command, check=True)


def resource_names(kernel, exe, kind):
    """The (name, language) of every resource of one kind; a name is a number or a text."""
    found = []
    enum_languages = ctypes.WINFUNCTYPE(
        wintypes.BOOL, wintypes.HMODULE, ctypes.c_void_p, ctypes.c_void_p, wintypes.WORD, ctypes.c_void_p)
    enum_names = ctypes.WINFUNCTYPE(
        wintypes.BOOL, wintypes.HMODULE, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p)

    @enum_languages
    def on_language(_module, _kind, name, language, _param):
        found.append((name if name < 0x10000 else ctypes.wstring_at(name), language))
        return True

    @enum_names
    def on_name(module, kind, name, _param):
        kernel.EnumResourceLanguagesW(module, ctypes.c_void_p(kind), ctypes.c_void_p(name), on_language, None)
        return True

    as_data = 2
    kernel.LoadLibraryExW.restype = wintypes.HMODULE
    module = kernel.LoadLibraryExW(str(exe), None, as_data)
    if not module:
        raise ctypes.WinError(ctypes.get_last_error())
    kernel.EnumResourceNamesW.argtypes = [wintypes.HMODULE, ctypes.c_void_p, enum_names, ctypes.c_void_p]
    kernel.EnumResourceLanguagesW.argtypes = [
        wintypes.HMODULE, ctypes.c_void_p, ctypes.c_void_p, enum_languages, ctypes.c_void_p]
    kernel.EnumResourceNamesW(module, kind, on_name, None)
    kernel.FreeLibrary(wintypes.HMODULE(module))
    return found


def replace_resources(exe, kinds, new):
    """Puts the new (kind, name, content) resources in place of all of these kinds, with Windows' functions."""
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    old = [(kind, *item) for kind in kinds for item in resource_names(kernel, exe, kind)]
    kernel.BeginUpdateResourceW.restype = wintypes.HANDLE
    kernel.UpdateResourceW.argtypes = [
        wintypes.HANDLE, ctypes.c_void_p, ctypes.c_void_p, wintypes.WORD, ctypes.c_char_p, wintypes.DWORD]
    kernel.EndUpdateResourceW.argtypes = [wintypes.HANDLE, wintypes.BOOL]
    handle = kernel.BeginUpdateResourceW(str(exe), False)

    def update(kind, name, language, content):
        text = ctypes.create_unicode_buffer(name) if isinstance(name, str) else None
        pointer = ctypes.cast(text, ctypes.c_void_p) if text else ctypes.c_void_p(name)
        size = len(content) if content else 0
        if not kernel.UpdateResourceW(handle, kind, pointer, language, content, size):
            raise ctypes.WinError(ctypes.get_last_error())

    for kind, name, language in old:
        update(kind, name, language, None)
    for kind, name, content in new:
        update(kind, name, ENGLISH_US, content)
    if not kernel.EndUpdateResourceW(handle, False):
        raise ctypes.WinError(ctypes.get_last_error())


def set_icon(exe, ico):
    """Puts the app's icon in place of Java's."""
    data = ico.read_bytes()
    count = struct.unpack_from("<3H", data)[2]
    entries = [struct.unpack_from("<4B2H2I", data, 6 + 16 * i) for i in range(count)]
    icons = []
    group = struct.pack("<3H", 0, 1, count)
    for number, entry in enumerate(entries, start=1):
        size, offset = entry[6], entry[7]
        icons.append((RT_ICON, number, data[offset:offset + size]))
        group += struct.pack("<4B2HIH", *entry[:7], number)
    replace_resources(exe, (RT_ICON, RT_GROUP_ICON), [*icons, (RT_GROUP_ICON, 1, group)])


def version_block(key, value=b"", children=()):
    """One block of the version info (VS_VERSIONINFO and what is in it); a text value is a str, any other is bytes."""
    def padded(content):
        return content + bytes(-len(content) % 4)

    is_text = isinstance(value, str)
    content = (value + "\0").encode("utf-16-le") if is_text else value
    # The length of a text is counted in characters. The header is 6 bytes, and it counts in the alignment.
    length = len(content) // 2 if is_text else len(content)
    body = padded(bytes(6) + (key + "\0").encode("utf-16-le")) + content
    for child in children:
        body = padded(body) + child
    return struct.pack("<3H", len(body), length, int(is_text)) + body[6:]


def set_version_info(exe, version):
    """Puts the app's name and version in place of Java's: Windows shows these, for example among the startup apps."""
    texts = {
        "CompanyName": "Répássy László",
        "FileDescription": "Tawa",
        "FileVersion": version,
        "InternalName": "Tawa",
        "LegalCopyright": "Copyright © 2026 Laszlo Repassy",
        "OriginalFilename": "Tawa.exe",
        "ProductName": "Tawa",
        "ProductVersion": version,
    }
    year, month, day = map(int, version.split("-"))
    number = (year << 16 | month, day << 16)
    # VS_FIXEDFILEINFO: signature, structure version, file and product version, flags, Windows (NT), application.
    fixed = struct.pack("<13I", 0xFEEF04BD, 0x10000, *number, *number, 0x3F, 0, 0x40004, 1, 0, 0, 0)
    strings = version_block("StringFileInfo", children=[
        version_block(f"{ENGLISH_US:04x}{UTF16:04x}", children=[version_block(*text) for text in texts.items()])])
    languages = version_block("VarFileInfo", children=[
        version_block("Translation", struct.pack("<2H", ENGLISH_US, UTF16))])
    info = version_block("VS_VERSION_INFO", fixed, [strings, languages])
    replace_resources(exe, (RT_VERSION,), [(RT_VERSION, 1, info)])


def main(version=None, build_time=""):
    """Only publish.py gives a build time."""
    version = version or datetime.date.today().isoformat()
    docker("app", version, build_time)
    # Has to be done before the exe is packed; the container has no tool for it.
    set_icon(OUT / "Tawa" / "Tawa.exe", OUT / "Tawa" / "tawa.ico")
    set_version_info(OUT / "Tawa" / "Tawa.exe", version)
    docker("installer", version)
    for made in (OUT / "Tawa" / "Tawa.exe", OUT / "Tawa-setup.exe"):
        print(f"{made} ({made.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
