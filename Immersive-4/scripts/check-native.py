"""Verify APK ELF PT_LOAD page alignment and required arm64 JNI library."""
import struct
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as apk:
    libs = [n for n in apk.namelist() if n.startswith("lib/") and n.endswith(".so")]
    if "lib/arm64-v8a/libgojni.so" not in libs:
        raise SystemExit("Missing ARM64 Go JNI library")
    for name in libs:
        data = apk.read(name)
        if data[:4] != b"\x7fELF" or data[4] != 2 or data[5] != 1:
            raise SystemExit(f"Unexpected ELF format: {name}")
        phoff = struct.unpack_from("<Q", data, 32)[0]
        entsize, count = struct.unpack_from("<HH", data, 54)
        if entsize < 56 or phoff + entsize * count > len(data):
            raise SystemExit(f"Invalid ELF program headers: {name}")
        loads = 0
        for i in range(count):
            kind, _, offset, vaddr, _, _, _, align = struct.unpack_from(
                "<IIQQQQQQ", data, phoff + entsize * i)
            if kind == 1:
                loads += 1
                if align < 16384 or (vaddr - offset) % 16384:
                    raise SystemExit(f"FAIL: {name} PT_LOAD alignment={align}")
        if not loads:
            raise SystemExit(f"No PT_LOAD segments: {name}")
        print(f"PASS: {name}: {loads} aligned PT_LOAD segments")
