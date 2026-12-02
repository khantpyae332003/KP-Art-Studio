"""Verify native ELF PT_LOAD alignment separately from APK ZIP alignment."""
import argparse
import struct
import zipfile

PAGE = 16 * 1024
MACHINES = {"arm64-v8a": 183, "x86_64": 62}


def verify_elf(data, abi):
    if len(data) < 64 or data[:6] != b"\x7fELF\x02\x01":
        raise ValueError("Expected little-endian ELF64")
    machine = struct.unpack_from("<H", data, 18)[0]
    if machine != MACHINES[abi]:
        raise ValueError(f"Wrong ELF machine: {machine} for {abi}")
    phoff = struct.unpack_from("<Q", data, 32)[0]
    entsize, count = struct.unpack_from("<HH", data, 54)
    if entsize < 56 or not count or phoff < 64 or phoff + entsize * count > len(data):
        raise ValueError("Invalid program header table")
    loads = 0
    for i in range(count):
        kind, flags, offset, vaddr, paddr, filesz, memsz, align = struct.unpack_from(
            "<IIQQQQQQ", data, phoff + i * entsize)
        if kind != 1:  # PT_LOAD
            continue
        loads += 1
        if align < PAGE or align & (align - 1) or offset % align != vaddr % align:
            raise ValueError(f"PT_LOAD {i}: incompatible alignment {align:#x}")
        if filesz > memsz or offset + filesz > len(data):
            raise ValueError(f"PT_LOAD {i}: invalid segment bounds")
    if not loads:
        raise ValueError("No PT_LOAD segments")
    return loads


def verify_apk(path, arm64_only=False):
    seen = set()
    checked = 0
    with zipfile.ZipFile(path) as apk:
        for info in apk.infolist():
            parts = info.filename.split("/")
            if len(parts) != 3 or parts[0] != "lib" or not parts[2].endswith(".so"):
                continue
            abi = parts[1]
            if arm64_only and abi != "arm64-v8a":
                raise ValueError(f"Unexpected ABI in ARM64 APK: {abi}")
            seen.add(abi)
            if abi in MACHINES:
                try:
                    count = verify_elf(apk.read(info), abi)
                except ValueError as error:
                    raise ValueError(f"{info.filename}: {error}") from error
                checked += 1
                print(f"PASS {info.filename}: {count} aligned LOAD segments")
    if "arm64-v8a" not in seen or not checked:
        raise ValueError("No ARM64 native libraries verified")
    print(f"PASS {path}: {checked} 64-bit ELF libraries; ABIs {sorted(seen)}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk")
    parser.add_argument("--arm64-only", action="store_true")
    args = parser.parse_args()
    verify_apk(args.apk, args.arm64_only)
