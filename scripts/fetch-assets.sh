#!/usr/bin/env bash
# Tải thư viện native sherpa-onnx và model giọng vào app/src/<biến thể>/.
# Cách dùng: scripts/fetch-assets.sh [piper|supertonic|cake|valtec|all]   (mặc định: all = piper + supertonic)
# 'cake' (Hugging Face) và 'valtec' (khoảng 173 MB) tách riêng, để lỗi mạng không làm hỏng các biến thể kia.
# Chạy lại an toàn nhiều lần. Dừng ngay nếu tải hỏng hoặc sai nội dung (sha256).
set -euo pipefail

WHICH="${1:-all}"
case "$WHICH" in piper|supertonic|cake|valtec|all) ;; *) echo "Tham số không hợp lệ: $WHICH"; exit 2 ;; esac

REL="https://github.com/k2-fsa/sherpa-onnx/releases/download"

# --- Piper: sherpa-onnx v1.13.8 (espeak-ng tích hợp) + model vais1000
PIPER_SHERPA="v1.13.8"
PIPER_JNI_SHA256="2ff63469a71cb6009aa2e3ed5f4a670f8abdcbe4bb9ffd23776afc792a6b4f44"
PIPER_MODEL="vits-piper-vi_VN-vais1000-medium"
PIPER_ONNX_SHA256="df1512ef3265609f147ae23726b8c8867c6d28e60acb9ffca3545e11783b809f"

# --- Supertonic: sherpa-onnx v2.0.4 + model Supertonic 3 int8
SUPER_SHERPA="v2.0.4"
SUPER_JNI_SHA256="f173fd0253aba5a2258816a72dc2789e34f9a7ac27d29994e347adb9bdfe7305"
SUPER_MODEL="sherpa-onnx-supertonic-3-tts-int8-2026-05-11"
SUPER_TAR_SHA256="82fa96f91c4ef8abaae3a14a3f4153facf88bed821d1f7331cec2700f432c427"

PY="${PYTHON:-python3}"

# --- Valtec-TTS (tronghieuit/v-tts, CC BY-NC 4.0), file model nằm trong thư mục Android của repo, ghim theo commit
VALTEC_REV="e22eef3267869375e40a096b376cde94aa41e610"
VALTEC_BASE="https://raw.githubusercontent.com/tronghieuit/v-tts/$VALTEC_REV"
VALTEC_ASSETS="deployments/android/app/src/main/assets"
declare -A VALTEC_SHA=(
  [text_encoder.onnx]="d5485251d2c5ab35cf668a3bba1301f658a9d392ab8a1c849d24c869a3c29979"
  [duration_predictor.onnx]="6f8a237b21f7e62f0b559022f5097617855b579e57977618f0169cc80dba444d"
  [flow.onnx]="fcfbe0b7ead1ecf59911d01a0227e9122ecac2a543753b85beab3fbe7af1eec3"
  [decoder.onnx]="2b24b15f3527c62b2a5c668a5a5a25573bb958df14ef6a00c9ba2dce65346a9f"
  [tts_config.json]="e78344bc5b5a97366880362d57718226ba6a5a4a6c4ccfaf61e19277c5a7cc79"
)
VALTEC_LICENSE_SHA="7608833683d6fd30a5f82c9720f4e0adbacc8baa671d4af70968c114f02d1717"

# --- Cake: Piper v3 của CakeByVPBank (MIT), tải từ Hugging Face, ghim theo commit
CAKE_REV="fc25d3f2100086316aa1efe7e0411a79b8ab0c21"
CAKE_BASE="${CAKE_BASE:-https://huggingface.co/CakeByVPBank/piper-pgl-v4-vi_VN-version39_epoch39/resolve/$CAKE_REV}"
CAKE_ONNX="${CAKE_ONNX:-vi_VN-csa-voice-piper-v3-medium.onnx}"
CAKE_ONNX_SHA256="${CAKE_ONNX_SHA256:-99424831c88afec929eba3aef83a1b3d92f261b0bdc771bc2458f7f1ba63b6d2}"
CAKE_EXPECT_SPEAKERS="${CAKE_EXPECT_SPEAKERS:-5}"

cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

fetch_jni() { # $1=biến thể $2=phiên bản sherpa $3=sha256
  local flavor="$1" ver="$2" sha="$3" dest="app/src/$1/jniLibs"
  echo "== [$flavor] Tải thư viện native sherpa-onnx $ver"
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/jni-$flavor.tar.bz2" "$REL/$ver/sherpa-onnx-$ver-android.tar.bz2"
  echo "$sha  $TMP/jni-$flavor.tar.bz2" | sha256sum -c -
  mkdir -p "$TMP/jni-$flavor"
  tar xjf "$TMP/jni-$flavor.tar.bz2" -C "$TMP/jni-$flavor" ./jniLibs/arm64-v8a ./jniLibs/armeabi-v7a
  rm -rf "$dest"
  mkdir -p "$dest"
  cp -r "$TMP/jni-$flavor/jniLibs/arm64-v8a" "$TMP/jni-$flavor/jniLibs/armeabi-v7a" "$dest/"
  rm -f "$dest"/*/README.md
  [ -f "$dest/arm64-v8a/libsherpa-onnx-jni.so" ] || { echo "Thiếu libsherpa-onnx-jni.so ($flavor)"; exit 1; }
}

if [ "$WHICH" = "piper" ] || [ "$WHICH" = "all" ]; then
  fetch_jni piper "$PIPER_SHERPA" "$PIPER_JNI_SHA256"
  echo "== [piper] Tải model $PIPER_MODEL"
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/piper.tar.bz2" "$REL/tts-models/$PIPER_MODEL.tar.bz2"
  mkdir -p "$TMP/piper"
  tar xjf "$TMP/piper.tar.bz2" -C "$TMP/piper"
  echo "$PIPER_ONNX_SHA256  $TMP/piper/$PIPER_MODEL/vi_VN-vais1000-medium.onnx" | sha256sum -c -
  rm -rf "app/src/piper/assets/$PIPER_MODEL"
  mkdir -p app/src/piper/assets
  cp -r "$TMP/piper/$PIPER_MODEL" "app/src/piper/assets/$PIPER_MODEL"
  for f in vi_VN-vais1000-medium.onnx tokens.txt espeak-ng-data/vi_dict; do
    [ -e "app/src/piper/assets/$PIPER_MODEL/$f" ] || { echo "Thiếu $f trong model piper"; exit 1; }
  done
fi

if [ "$WHICH" = "supertonic" ] || [ "$WHICH" = "all" ]; then
  fetch_jni supertonic "$SUPER_SHERPA" "$SUPER_JNI_SHA256"
  echo "== [supertonic] Tải model $SUPER_MODEL"
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/super.tar.bz2" "$REL/tts-models/$SUPER_MODEL.tar.bz2"
  echo "$SUPER_TAR_SHA256  $TMP/super.tar.bz2" | sha256sum -c -
  mkdir -p "$TMP/super"
  tar xjf "$TMP/super.tar.bz2" -C "$TMP/super"
  rm -rf app/src/supertonic/assets/supertonic-3-int8
  mkdir -p app/src/supertonic/assets
  cp -r "$TMP/super/$SUPER_MODEL" app/src/supertonic/assets/supertonic-3-int8
  for f in duration_predictor.int8.onnx text_encoder.int8.onnx vector_estimator.int8.onnx vocoder.int8.onnx tts.json unicode_indexer.bin voice.bin; do
    [ -e "app/src/supertonic/assets/supertonic-3-int8/$f" ] || { echo "Thiếu $f trong model supertonic"; exit 1; }
  done
fi
if [ "$WHICH" = "cake" ]; then
  "$PY" -c "import onnx" 2>/dev/null || { echo "Thiếu thư viện Python 'onnx' (pip install onnx)"; exit 1; }
  fetch_jni cake "$PIPER_SHERPA" "$PIPER_JNI_SHA256"
  echo "== [cake] Tải model từ Hugging Face (commit ${CAKE_REV:0:7})"
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/cake.onnx" "$CAKE_BASE/$CAKE_ONNX"
  echo "$CAKE_ONNX_SHA256  $TMP/cake.onnx" | sha256sum -c -
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/cake.onnx.json" "$CAKE_BASE/$CAKE_ONNX.json"
  "$PY" - "$TMP/cake.onnx.json" "$CAKE_EXPECT_SPEAKERS" <<'PYEOF'
import json, sys
cfg = json.load(open(sys.argv[1], encoding="utf-8"))
expect = int(sys.argv[2])
assert cfg["audio"]["sample_rate"] == 22050, cfg["audio"]
assert cfg["espeak"]["voice"] == "vi", cfg["espeak"]
assert cfg["num_speakers"] == expect, (cfg["num_speakers"], expect)
print("json hợp lệ: 22050 Hz, espeak vi,", expect, "giọng")
PYEOF
  # Dữ liệu espeak-ng lấy từ gói vais1000 (cùng phiên bản sherpa-onnx đã dùng ở biến thể piper)
  curl -fL --retry 3 --retry-delay 3 -o "$TMP/piper-espeak.tar.bz2" "$REL/tts-models/$PIPER_MODEL.tar.bz2"
  mkdir -p "$TMP/piper-espeak"
  tar xjf "$TMP/piper-espeak.tar.bz2" -C "$TMP/piper-espeak" "$PIPER_MODEL/espeak-ng-data"
  "$PY" scripts/prepare_piper_for_sherpa.py --onnx "$TMP/cake.onnx" --json "$TMP/cake.onnx.json" --out-dir "$TMP/cake-out"
  rm -rf app/src/cake/assets/cake-vi-5spk
  mkdir -p app/src/cake/assets/cake-vi-5spk
  cp "$TMP/cake-out/model.onnx" "$TMP/cake-out/tokens.txt" app/src/cake/assets/cake-vi-5spk/
  cp -r "$TMP/piper-espeak/$PIPER_MODEL/espeak-ng-data" app/src/cake/assets/cake-vi-5spk/espeak-ng-data
  cp "$TMP/cake.onnx.json" app/src/cake/assets/cake-vi-5spk/model.onnx.json
  printf '%s\n' "Model: CakeByVPBank/piper-pgl-v4-vi_VN-version39_epoch39 (commit $CAKE_REV)" "Giấy phép theo model card: MIT" "Đã thêm metadata cho sherpa-onnx bằng scripts/prepare_piper_for_sherpa.py (không đổi trọng số)." > app/src/cake/assets/cake-vi-5spk/MODEL_SOURCE.txt
  for f in model.onnx tokens.txt espeak-ng-data/vi_dict; do
    [ -e "app/src/cake/assets/cake-vi-5spk/$f" ] || { echo "Thiếu $f trong model cake"; exit 1; }
  done
fi
if [ "$WHICH" = "valtec" ]; then
  echo "== [valtec] Tải model Valtec-TTS (commit ${VALTEC_REV:0:7}), khoảng 173 MB"
  DEST="app/src/valtec/assets/valtec-vi"
  rm -rf "$DEST"
  mkdir -p "$DEST"
  for f in "${!VALTEC_SHA[@]}"; do
    curl -fL --retry 3 --retry-delay 3 -o "$DEST/$f" "$VALTEC_BASE/$VALTEC_ASSETS/$f"
    echo "${VALTEC_SHA[$f]}  $DEST/$f" | sha256sum -c -
  done
  curl -fL --retry 3 --retry-delay 3 -o "$DEST/LICENSE.txt" "$VALTEC_BASE/LICENSE"
  echo "$VALTEC_LICENSE_SHA  $DEST/LICENSE.txt" | sha256sum -c -
  printf '%s\n' "Valtec-TTS (https://github.com/tronghieuit/v-tts), giấy phép CC BY-NC 4.0, chỉ dùng phi thương mại." "Model lấy nguyên bản từ thư mục deployments/android của repo, commit $VALTEC_REV." > "$DEST/MODEL_SOURCE.txt"
fi
echo "== Xong"
