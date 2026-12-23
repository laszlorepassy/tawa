"""Builds the Windows app in Docker (WSL Debian), without installing anything on Windows.

Makes out/windows/Tawa, a folder that runs from anywhere (Tawa.exe), and out/windows/Tawa-setup.exe, its installer."""
import ctypes
import datetime
import struct
import subprocess
import sys
from ctypes import wintypes
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "out" / "windows"
RT_ICON = 3
RT_GROUP_ICON = 14
ENGLISH_US = 1033


def docker(step, version):
    command = ["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--",
               "sh", "docker/windows/run.sh", step, version]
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


def set_icon(exe, ico):
    """Puts the app's icon in place of Java's, with Windows' own functions for it."""
    data = ico.read_bytes()
    count = struct.unpack_from("<3H", data)[2]
    entries = [struct.unpack_from("<4B2H2I", data, 6 + 16 * i) for i in range(count)]
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    old = [(kind, *item) for kind in (RT_ICON, RT_GROUP_ICON) for item in resource_names(kernel, exe, kind)]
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
    group = struct.pack("<3H", 0, 1, count)
    for number, entry in enumerate(entries, start=1):
        size, offset = entry[6], entry[7]
        update(RT_ICON, number, ENGLISH_US, data[offset:offset + size])
        group += struct.pack("<4B2HIH", *entry[:7], number)
    update(RT_GROUP_ICON, 1, ENGLISH_US, group)
    if not kernel.EndUpdateResourceW(handle, False):
        raise ctypes.WinError(ctypes.get_last_error())


def main():
    version = datetime.date.today().isoformat()
    docker("app", version)
    # Has to be done before the exe is packed; the container has no tool for it.
    set_icon(OUT / "Tawa" / "Tawa.exe", OUT / "Tawa" / "tawa.ico")
    docker("installer", version)
    for made in (OUT / "Tawa" / "Tawa.exe", OUT / "Tawa-setup.exe"):
        print(f"{made} ({made.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
