"""Makes the key that signs the app's releases. Run it once, in a terminal: python make_release_key.py

Android installs an update only if it is signed with the same key as the installed app, so the folder this
makes has to be backed up. Nothing of it belongs in the repository."""
import getpass
import subprocess
import sys

from build import KEY_STORE, PASSWORD, ROOT, SIGNING, wsl_path

MIN_LENGTH = 10
KEYTOOL = (
    "keytool -genkeypair -keystore /signing/release.jks -storetype PKCS12 -storepass:file /signing/password "
    "-alias tawa -keyalg RSA -keysize 4096 -validity 36500 -dname CN=Tawa"
)


def ask_password():
    print(f"Choose a password for the key: at least {MIN_LENGTH} characters, without accents.")
    while True:
        password = getpass.getpass("Password: ")
        if len(password) < MIN_LENGTH or not password.isascii() or not password.isprintable() or " " in password:
            print(f"At least {MIN_LENGTH} characters, only unaccented letters, digits and signs, no spaces.")
        elif getpass.getpass("Once more: ") != password:
            print("The two are not the same.")
        else:
            return password


def in_wsl(*command):
    return subprocess.run(["wsl", "-d", "Debian", "-u", "root", "--cd", str(ROOT), "--", *command]).returncode


def main():
    if KEY_STORE.exists() or PASSWORD.exists():
        sys.exit(f"There is a key in {SIGNING} already. It is not replaced: updates need the same key.")
    if in_wsl("docker", "build", "-q", "-t", "tawa-build", "docker") != 0:
        sys.exit("The Docker image could not be built, no key was made.")
    password = ask_password()
    SIGNING.mkdir(parents=True, exist_ok=True)
    PASSWORD.write_text(password, encoding="ascii")
    mount = f"{wsl_path(SIGNING)}:/signing"
    if in_wsl("docker", "run", "--rm", "-v", mount, "tawa-build", *KEYTOOL.split()) != 0 or not KEY_STORE.exists():
        KEY_STORE.unlink(missing_ok=True)
        PASSWORD.unlink()
        sys.exit("The key could not be made.")
    print(f"\nThe key and its password are in {SIGNING}")
    print("Back up this folder now, to a place only you can read. Without it no update can be installed over the")
    print("app: it would have to be uninstalled, with its data, and installed again.")


if __name__ == "__main__":
    main()
