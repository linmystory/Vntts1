#!/usr/bin/env python3
"""Chuẩn bị một model Piper (.onnx + .onnx.json) để sherpa-onnx đọc được.

sherpa-onnx cần metadata nằm trong file .onnx và file tokens.txt. Model Piper gốc
không có hai thứ này. Script chỉ THÊM metadata và sinh tokens.txt, không đổi trọng số.

Dùng:  prepare_piper_for_sherpa.py --onnx a.onnx --json a.onnx.json --out-dir DIR
Cần:   pip install onnx
"""
import argparse
import json
import os
import sys

import onnx

REQUIRED_KEYS = ("audio", "espeak", "num_speakers", "phoneme_id_map")


def build_tokens(phoneme_id_map):
    """Mỗi dòng: '<ký hiệu> <id>', sắp theo id (giống script chính thức của sherpa-onnx)."""
    pairs = []
    for symbol, ids in phoneme_id_map.items():
        for i in ids:
            pairs.append((int(i), symbol))
    pairs.sort()
    ids = [p[0] for p in pairs]
    if len(set(ids)) != len(ids):
        raise ValueError("phoneme_id_map có id bị trùng")
    return "".join(f"{sym} {i}\n" for i, sym in pairs)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--onnx", required=True)
    ap.add_argument("--json", required=True)
    ap.add_argument("--out-dir", required=True)
    ap.add_argument("--language", default="Vietnamese")
    args = ap.parse_args()

    with open(args.json, encoding="utf-8") as f:
        cfg = json.load(f)
    for k in REQUIRED_KEYS:
        if k not in cfg:
            sys.exit(f"File json thiếu khóa '{k}'")
    if cfg.get("phoneme_type") not in (None, "espeak"):
        sys.exit(f"Chỉ hỗ trợ phoneme_type=espeak, nhận được: {cfg.get('phoneme_type')}")

    sample_rate = int(cfg["audio"]["sample_rate"])
    voice = str(cfg["espeak"]["voice"])
    n_speakers = int(cfg["num_speakers"])

    model = onnx.load(args.onnx)
    input_names = [i.name for i in model.graph.input]
    expected = ["input", "input_lengths", "scales"] + (["sid"] if n_speakers > 1 else [])
    if input_names != expected:
        sys.exit(f"Đầu vào của model là {input_names}, mong đợi {expected}")

    meta = {
        "model_type": "vits",
        "comment": "piper",
        "language": args.language,
        "voice": voice,
        "has_espeak": "1",
        "n_speakers": str(n_speakers),
        "sample_rate": str(sample_rate),
    }
    # Xóa khóa cũ trùng tên rồi thêm lại, tránh bị nhân đôi.
    keep = [kv for kv in model.metadata_props if kv.key not in meta]
    del model.metadata_props[:]
    model.metadata_props.extend(keep)
    for k, v in meta.items():
        entry = model.metadata_props.add()
        entry.key, entry.value = k, v

    os.makedirs(args.out_dir, exist_ok=True)
    onnx.save(model, os.path.join(args.out_dir, "model.onnx"))
    with open(os.path.join(args.out_dir, "tokens.txt"), "w", encoding="utf-8") as f:
        f.write(build_tokens(cfg["phoneme_id_map"]))
    print(f"OK: n_speakers={n_speakers} sample_rate={sample_rate} voice={voice} inputs={input_names}")


if __name__ == "__main__":
    main()
