#!/usr/bin/env python3
"""Kiểm tra thư viện native 64 bit trong APK có căn chỉnh 16 KB (yêu cầu của Android 15 trở lên trên máy dùng trang 16 KB).

Cách dùng: check_16kb.py app-a.apk app-b.apk ...
In cảnh báo (::warning::) cho từng thư viện không đạt. Luôn thoát với mã 0 trừ khi có --strict.
"""
import struct
import sys
import zipfile

PAGE = 16384


def elf_max_load_align(data):
    if data[:4] != b"\x7fELF":
        return None
    is64 = data[4] == 2
    if not is64:
        return None  # 32 bit không bị yêu cầu
    phoff = struct.unpack_from("<Q", data, 32)[0]
    phentsize, phnum = struct.unpack_from("<HH", data, 54)
    aligns = []
    for i in range(phnum):
        off = phoff + i * phentsize
        p_type = struct.unpack_from("<I", data, off)[0]
        if p_type == 1:  # PT_LOAD
            aligns.append(struct.unpack_from("<Q", data, off + 48)[0])
    return min(aligns) if aligns else None


def local_data_offset(zf, info):
    # tiêu đề cục bộ: 30 byte cố định + độ dài tên + độ dài trường mở rộng
    zf.fp.seek(info.header_offset)
    hdr = zf.fp.read(30)
    name_len, extra_len = struct.unpack_from("<HH", hdr, 26)
    return info.header_offset + 30 + name_len + extra_len


def check(path):
    problems = 0
    with zipfile.ZipFile(path) as zf:
        for info in zf.infolist():
            if not (info.filename.startswith("lib/") and info.filename.endswith(".so")):
                continue
            if "/arm64-v8a/" not in info.filename and "/x86_64/" not in info.filename:
                continue
            data = zf.read(info)
            align = elf_max_load_align(data)
            if align is not None and align < PAGE:
                print(f"::warning::{path}: {info.filename} có căn chỉnh ELF {align}, cần ít nhất {PAGE}")
                problems += 1
            if info.compress_type == zipfile.ZIP_STORED:
                off = local_data_offset(zf, info)
                if off % PAGE != 0:
                    print(f"::warning::{path}: {info.filename} nằm lệch trong tệp zip (vị trí {off}, cần chia hết cho {PAGE})")
                    problems += 1
    print(f"{path}: {'đạt' if problems == 0 else str(problems) + ' cảnh báo'}")
    return problems


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    strict = "--strict" in sys.argv
    total = sum(check(p) for p in args)
    sys.exit(1 if (strict and total) else 0)


if __name__ == "__main__":
    main()
