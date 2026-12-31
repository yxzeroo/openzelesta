"""Builds the distributable ZelestaLauncher.exe: outer program + launcher image.

Not part of what was recovered: the vendor's own packing step is unknown. It produces the layout that stub/src/pack.cpp
reads, which was checked against the shipped file.

  gradle jar imageApp
  python make_launcher_exe.py --stub stub.exe --app build/image/ZelestaLauncher/app --runtime <jlink image>
         --native zelesta-launcher-native.dll --jar build/libs/launcher.jar --out ZelestaLauncher.exe
         [--version 1.0.0] [--signature signature.json] [--epoch 32 hex digits]

The runtime is a jlink image of JDK 21 with java.base, java.datatransfer, java.xml, java.prefs, java.desktop,
java.logging, java.management, java.net.http, jdk.crypto.ec, jdk.unsupported.
"""

import argparse
import hashlib
import io
import os
import re
import secrets
import struct
import zipfile

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

TIME = (1980, 2, 1, 0, 0, 0)


def pack_key():
    """The key of stub/src/pack_key.h, so that there is only one place to change it."""
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "stub", "src", "pack_key.h")
    with open(path, encoding="utf-8") as header:
        halves = re.findall(r"kPackKey[AB]\[32\] = \{(.*?)\};", header.read(), re.S)
    a, b = (bytes(int(x, 16) for x in re.findall(r"0x([0-9A-F]{2})", half)) for half in halves)
    return bytes(x ^ y for x, y in zip(a, b, strict=True))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for name in ("stub", "app", "runtime", "jar", "out"):
        parser.add_argument("--" + name, required=True)
    parser.add_argument("--native", help="optional zelesta-launcher-native.dll (not loaded in standalone mode)")
    parser.add_argument("--version", default="1.0.0")
    parser.add_argument("--signature", help="build signature of the site, becomes build-metadata.json")
    parser.add_argument("--epoch", default=secrets.token_hex(16))
    args = parser.parse_args()

    with open(args.jar, "rb") as jar:
        nonce = secrets.token_bytes(12)
        package = nonce + AESGCM(pack_key()).encrypt(nonce, jar.read(), None)

    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as image:

        def add(name, data):
            info = zipfile.ZipInfo("ZelestaLauncher/" + name, TIME)
            info.compress_type = zipfile.ZIP_DEFLATED
            image.writestr(info, data)

        for source, target in ((args.app, "app"), (args.runtime, "runtime")):
            for directory, names, files in os.walk(source):
                names.sort()
                for file in sorted(files):
                    path = os.path.join(directory, file)
                    with open(path, "rb") as content:
                        add(target + "/" + os.path.relpath(path, source).replace(os.sep, "/"), content.read())
        if args.native:
            with open(args.native, "rb") as native:
                add("app/zelesta-launcher-native.dll", native.read())
        add("app/launcher.zenc", package)

    packed = buffer.getvalue()
    version = f"{args.version}-{hashlib.sha256(packed).hexdigest()[:12]}"
    if len(version) > 32 or not re.fullmatch(r"[0-9A-Za-z.-]+", version):
        parser.error("version must be at most 19 characters of 0-9 A-Z a-z . -")
    if not re.fullmatch(r"[0-9a-f]{32}", args.epoch):
        parser.error("epoch must be 32 hex digits")
    with open(args.stub, "rb") as stub, open(args.out, "wb") as out:
        out.write(stub.read())
        out.write(b"ZLSEPOCH" + args.epoch.encode())
        out.write(packed)
        out.write(struct.pack("<Q32s8s", len(packed), version.encode(), b"ZELPAK01"))
        if args.signature:
            with open(args.signature, "rb") as signature:
                data = signature.read()
            if not 0 < len(data) <= 0x2000:
                parser.error("signature must have 1 to 8192 bytes")
            out.write(data + struct.pack("<I", len(data)) + b"ZELSIG01")
    print(version)


if __name__ == "__main__":
    main()
