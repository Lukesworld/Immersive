import hashlib
import re
import struct
import sys
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile, ZIP_DEFLATED

NS = "http://schemas.android.com/apk/res/android"
A = "{" + NS + "}"
ACTIVITY = "io.newmanventures.forma.FormaActivity"
PREFIX = "Lio/newmanventures/forma/"
BASELINE = "a4f6168e018e4237a51bbb8f3ee690dc161fb2dfca3ba83d4f98c5231a2f0eba"
DEX = re.compile(r"classes(?:[0-9]+)?\.dex\Z")
ET.register_namespace("android", NS)

def check(condition, why):
    if not condition:
        raise SystemExit(why)

def original(p):
    check(hashlib.file_digest(Path(p).open("rb"), "sha256").hexdigest() == BASELINE,
          "Input is not the immutable original Forma APK")

def patch(p):
    t = ET.parse(p)
    root = t.getroot()
    check(root.get("package") == "com.placeholder.launcher", "Unexpected package")
    app = root.find("application")
    check(app is not None and not any(e.get(A + "name") == ACTIVITY for e in app),
          "Missing original application or preview already exists")
    a = ET.SubElement(app, "activity", {A + "name": ACTIVITY, A + "label": "Forma Next",
                                      A + "exported": "true", A + "enableOnBackInvokedCallback": "false",
                                      A + "windowSoftInputMode": "adjustResize"})
    f = ET.SubElement(a, "intent-filter")
    ET.SubElement(f, "action", {A + "name": "android.intent.action.MAIN"})
    ET.SubElement(f, "category", {A + "name": "android.intent.category.LAUNCHER"})
    t.write(p, encoding="utf-8", xml_declaration=True)

def canon(e):
    return (e.tag, sorted(e.attrib.items()), (e.text or "").strip(), [canon(x) for x in e])

def manifest(before, after):
    a, b = ET.parse(before).getroot(), ET.parse(after).getroot()
    app = b.find("application")
    check(app is not None, "Candidate has no application")
    additions = [e for e in app if e.get(A + "name") == ACTIVITY]
    check(len(additions) == 1 and additions[0].tag == "activity", "Expected one new activity")
    entry = additions[0]
    check(entry.get(A + "exported") == "true" and
          [e.get(A + "name") for e in entry.iter("category")] == ["android.intent.category.LAUNCHER"],
          "New entry must be opt-in, not a new HOME handler")
    app.remove(entry)
    check(canon(a) == canon(b), "Original manifest, privileges or component declarations changed")

def dex_defs(data):
    check(data[:4] == b"dex\n", "Not a DEX")
    def u(off):
        return struct.unpack_from("<I", data, off)[0]
    _, strings, _, types = struct.unpack_from("<IIII", data, 56)
    n, defs = struct.unpack_from("<II", data, 96)
    out = set()
    for offset in range(defs, defs + 32*n, 32):
        idx = u(types + 4*u(offset))
        start = u(strings + 4*idx)
        while data[start] & 128:
            start += 1
        start += 1
        end = data.index(b"\x00", start)
        out.add(data[start:end].decode("utf-8", errors="replace"))
    return out

def dexes(z):
    return {k: z.read(k) for k in z.namelist() if DEX.fullmatch(k)}

def append(base, target, added):
    original(base)
    payload = Path(added).read_bytes()
    extra = dex_defs(payload)
    check(extra and all(n.startswith(PREFIX) for n in extra), "Unexpected classes in additive DEX")
    check("Lio/newmanventures/forma/FormaActivity;" in extra, "New Activity class not found")
    with ZipFile(base) as a, ZipFile(target, "a", compression=ZIP_DEFLATED) as b:
        original_dexes = dexes(a)
        check(len(original_dexes) == 11 and dexes(b) == original_dexes, "Rebuild altered original DEX")
        originals = set().union(*(dex_defs(d) for d in original_dexes.values()))
        check(not (extra & originals), "Duplicate original class")
        check({"Lkotlin/jvm/internal/Intrinsics;", "Lkotlin/enums/EnumEntriesKt;"} <= originals,
              "Original runtime is missing required Kotlin classes")
        b.writestr("classes12.dex", payload)

def audit(base, target):
    original(base)
    with ZipFile(base) as a, ZipFile(target) as b:
        check(b.testzip() is None and len(b.namelist()) == len(set(b.namelist())), "Invalid archive")
        da, db = dexes(a), dexes(b)
        check(len(da) == 11 and set(db) - set(da) == {"classes12.dex"} and all(db.get(n) == d for n,d in da.items()),
              "Expected unchanged original DEX plus one additive DEX")
        def files(z):
            return {n:hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist()
                    if n.startswith(("lib/","assets/")) and not n.endswith("/")}
        check(files(a) == files(b), "Original native libraries or assets changed")
        print("Preserved 11 original DEX files and all packaged native/asset payloads.")

if __name__ == "__main__":
    {"verify-input": original, "patch": patch, "manifest": manifest, "append": append, "audit": audit}[sys.argv[1]](*sys.argv[2:])
