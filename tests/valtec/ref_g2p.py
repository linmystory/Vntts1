import sys, json, random, os, unicodedata
sys.path.insert(0, "/tmp/vt")
import edge_inference as E
import viphoneme
cfg = json.load(open("/tmp/vt/assets/tts_config.json", encoding="utf-8"))
g = E.VietnameseG2P(cfg["symbol_to_id"], cfg["language_id_map"]["VI"])
texts = [l.rstrip("\n") for l in open("/home/claude/tools/t8/sentences.txt", encoding="utf-8") if l.strip()]
# câu ngẫu nhiên từ danh sách từ phổ biến
P = os.path.join(os.path.dirname(viphoneme.__file__), "Popular.txt")
words = []
for line in open(P, encoding="utf-8"):
    for w in line.strip().lower().split():
        w = unicodedata.normalize("NFC", w)
        if w.isalpha(): words.append(w)
random.seed(5)
for _ in range(300):
    n = random.randint(3, 14)
    parts = []
    for i in range(n):
        parts.append(random.choice(words))
        r = random.random()
        if i < n - 1 and r < 0.12: parts[-1] += ","
        elif i < n - 1 and r < 0.16: parts[-1] += "."
    s = " ".join(parts) + random.choice([".", "", "!", "?"])
    if random.random() < 0.3: s = s.capitalize()
    texts.append(s)
with open("/home/claude/tools/t8/ref.jsonl", "w", encoding="utf-8") as f:
    for t in texts:
        p, tn, l = g.text_to_phonemes(t)
        f.write(json.dumps({"text": t, "p": p, "t": tn, "l": l}, ensure_ascii=False) + "\n")
print("đã tạo", len(texts), "câu tham chiếu")
