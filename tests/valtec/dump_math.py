import sys, struct, numpy as np
sys.path.insert(0, "/tmp/vt")
import edge_inference as E
tts = E.VietnameTTSEdge("/tmp/vt/assets")
texts = [l.strip() for l in open("/home/claude/tools/t8/sentences.txt", encoding="utf-8") if l.strip()][:24]
rng = np.random.default_rng(3)
cases = 0
with open("/home/claude/tools/t9/math_cases.bin", "wb") as f:
    for i, text in enumerate(texts):
        ph, tn, lg = tts.g2p.text_to_phonemes(text); ph, tn, lg = tts.g2p.add_blanks(ph, tn, lg)
        n = len(ph)
        enc = tts.text_encoder.run(None, {'phone_ids': np.array([ph], dtype=np.int64), 'phone_lengths': np.array([n], dtype=np.int64),
            'tone_ids': np.array([tn], dtype=np.int64), 'language_ids': np.array([lg], dtype=np.int64),
            'bert': np.zeros((1, 1024, n), np.float32), 'ja_bert': np.zeros((1, 768, n), np.float32), 'speaker_id': np.array([i % 5], dtype=np.int64)})
        x, mp, logsp, mask, g = enc
        logw = tts.duration_predictor.run(None, {'x': x, 'x_mask': mask, 'g': g})[0]
        for ls in (1.0, 0.8, 1.25):
            dur = np.ceil(np.exp(logw) * mask * np.float32(ls)).astype(np.int32)
            total = int(dur.sum()); C = mp.shape[1]
            emp = np.zeros((1, C, total), np.float32); elp = np.zeros((1, C, total), np.float32); fi = 0
            for t in range(n):
                for _ in range(int(dur[0, 0, t])):
                    emp[0, :, fi] = mp[0, :, t]; elp[0, :, fi] = logsp[0, :, t]; fi += 1
            noise = rng.standard_normal((1, C, total)).astype(np.float32)
            zp = (emp + np.exp(elp) * (noise * np.float32(0.667))).astype(np.float32)
            f.write(struct.pack("<iiif", C, n, total, ls))
            for arr in (logw.reshape(-1), mask.reshape(-1), mp.reshape(-1), logsp.reshape(-1), noise.reshape(-1), dur.reshape(-1), zp.reshape(-1)):
                f.write(arr.tobytes())
            cases += 1
print("đã ghi", cases, "ca toán học từ đầu ra thật của model")
