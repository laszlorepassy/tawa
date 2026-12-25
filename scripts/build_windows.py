"""Builds the Windows app in Docker, on Windows or Linux.

Makes out/windows/Tawa, a folder that runs from anywhere (Tawa.exe), and out/windows/Tawa-setup.exe, its installer."""
import datetime
import struct
import subprocess
import sys
from pathlib import Path

from build_source import source_env
from exe_resources import replace_resources

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "out" / "windows"
RT_ICON = 3
RT_GROUP_ICON = 14
RT_VERSION = 16
ENGLISH_US = 1033
UTF16 = 1200


def docker(step, version, build_time=""):
    command = ["sh", "docker/windows/run.sh", step, version, build_time]
    subprocess.run(command, cwd=ROOT, env=source_env(), check=True)


def set_icon(exe, ico):
    """Puts the app's icon in place of Java's."""
    data = ico.read_bytes()
    count = struct.unpack_from("<3H", data)[2]
    entries = [struct.unpack_from("<4B2H2I", data, 6 + 16 * i) for i in range(count)]
    icons = {}
    group = struct.pack("<3H", 0, 1, count)
    for number, entry in enumerate(entries, start=1):
        size, offset = entry[6], entry[7]
        icons[RT_ICON, number, ENGLISH_US] = data[offset:offset + size]
        group += struct.pack("<4B2HIH", *entry[:7], number)
    replace_resources(exe, {**icons, (RT_GROUP_ICON, 1, ENGLISH_US): group})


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
    replace_resources(exe, {(RT_VERSION, 1, ENGLISH_US): info})


def main(version=None, build_time=""):
    """Only publish.py gives a build time."""
    version = version or datetime.date.today().isoformat()
    docker("app", version, build_time)
    # Has to be done before the exe is packed.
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
