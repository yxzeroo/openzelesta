"""Shaders in client/shaders <-> ShaderSourceList.java, where the mod carries them encrypted.

  python veil_shaders.py           writes ShaderSourceList.java from client/shaders
  python veil_shaders.py --unpack  writes client/shaders from ShaderSourceList.java

New, not recovered: the vendor's build must have had such a step, but only its result is in the shipped mod.
"""

import base64
import re
import sys
from itertools import cycle
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SHADERS = ROOT / "shaders"
PACKAGE = ROOT / "src/client/java/zelesta/topka/other/utils/render/shader"
LIST = PACKAGE / "ShaderSourceList.java"
ENTRY = re.compile(r'"([^"|]+)\|(vsh|fsh)",(\s*)"([A-Za-z0-9+/=]*)"')


def key():
    provider = (PACKAGE / "ShaderSourceProvider.java").read_text("utf-8")
    return re.search(r'XOR_KEY = "([^"]+)"', provider).group(1).encode()


def veil(data):
    return bytes(a ^ b for a, b in zip(data, cycle(key())))


def main():
    source = LIST.read_text("utf-8")
    if "--unpack" in sys.argv[1:]:
        for name, kind, _, text in ENTRY.findall(source):
            target = SHADERS / f"{name}.{kind}"
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(veil(base64.b64decode(text)))
        return

    def replace(match):
        name, kind, space, _ = match.groups()
        text = base64.b64encode(veil((SHADERS / f"{name}.{kind}").read_bytes())).decode()
        return f'"{name}|{kind}",{space}"{text}"'

    LIST.write_text(ENTRY.sub(replace, source), "utf-8", newline="\n")


if __name__ == "__main__":
    main()
