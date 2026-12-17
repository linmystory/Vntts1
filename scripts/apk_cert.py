#!/usr/bin/env python3
"""In dấu vân tay SHA-256 của chứng chỉ ký trong APK. Hai bản cùng dấu vân tay thì cài đè lên nhau được."""
import struct
import subprocess
import sys


def signing_block(data):
    i = data.rfind(b"PK\x05\x06")
    cd = struct.unpack_from("<I", data, i + 16)[0]
    if data[cd - 16:cd] != b"APK Sig Block 42":
        return None
    size = struct.unpack_from("<Q", data, cd - 24)[0]
    pairs = data[cd - size - 8 + 8:cd - 24]
    out, p = {}, 0
    while p < len(pairs):
        n = struct.unpack_from("<Q", pairs, p)[0]
        out[struct.unpack_from("<I", pairs, p + 8)[0]] = pairs[p + 12:p + 8 + n]
        p += 8 + n
    return out


def certs(block):
    for scheme in (0x7109871A, 0xF05368C0):  # v2, v3
        v = block.get(scheme)
        if v is None:
            continue
        total = struct.unpack_from("<I", v, 0)[0]
        p = 4
        while p < 4 + total:
            n = struct.unpack_from("<I", v, p)[0]
            signer = v[p + 4:p + 4 + n]
            p += 4 + n
            sd_len = struct.unpack_from("<I", signer, 0)[0]
            sd = signer[4:4 + sd_len]
            if scheme == 0xF05368C0:
                pass
            q = 4 + struct.unpack_from("<I", sd, 0)[0]
            cl = struct.unpack_from("<I", sd, q)[0]
            q += 4
            end = q + cl
            while q < end:
                c = struct.unpack_from("<I", sd, q)[0]
                yield sd[q + 4:q + 4 + c]
                q += 4 + c
        return


def main():
    for path in sys.argv[1:]:
        data = open(path, "rb").read()
        blk = signing_block(data)
        if not blk:
            print(f"{path}: không thấy khối chữ ký")
            continue
        for der in certs(blk):
            r = subprocess.run(["openssl", "x509", "-inform", "der", "-noout", "-subject", "-fingerprint", "-sha256"],
                               input=der, capture_output=True)
            print(path.split("/")[-1], "|", r.stdout.decode().replace("\n", " | ").strip())
            break


if __name__ == "__main__":
    main()
