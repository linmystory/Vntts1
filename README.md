# VnTtsEngine 0.8.0

Bộ đọc tiếng Việt cho Android (TextToSpeechService, dùng được với TalkBack). **Chỉ hỗ trợ Android 15 trở lên** (minSdk 35).
Cài **một ứng dụng duy nhất** (`VnTts.apk`), chia hai phần, mỗi phần có danh sách để chọn giọng:

1. **Giọng offline** (chạy trên máy, không cần Internet): Valtec-TTS, 5 giọng (nữ Bắc, nữ Nam, nam Bắc hai giọng, nam Nam).
2. **Giọng online** (cần Internet và khóa API của bạn): Azure AI Speech và Google Cloud. App tải danh sách giọng tiếng Việt từ dịch vụ để bạn chọn. Mất mạng thì tự đọc bằng giọng offline.

Valtec theo giấy phép **CC BY-NC 4.0, chỉ dùng phi thương mại**: dùng cá nhân hoặc chia sẻ miễn phí, không bán, không gắn quảng cáo.

Ngoài bản chính, workflow còn build các bản **thử nghiệm** riêng lẻ (`VnTts-thu-nghiem-piper.apk`, `-cake`, `-supertonic`) để so sánh.
Các giọng này chưa gộp vào bản chính vì chúng dùng thư viện chạy model khác với Valtec, hai loại không để chung một ứng dụng được.
Ghi chú: Piper và Cake đã báo không nạp được trên một số máy, Supertonic đọc tiếng Việt chưa rõ. Mở "Chẩn đoán" trong ứng dụng để lấy báo cáo lỗi.

| Biến thể | Giọng | Thư viện chạy model | Giấy phép model |
|---|---|---|---|
| `vntts` (bản chính) | Valtec-TTS, 5 giọng, và giọng online | ONNX Runtime 1.31.1 | **CC BY-NC 4.0, chỉ dùng phi thương mại** |
| `piper` (thử nghiệm) | vais1000, 1 giọng | sherpa-onnx v1.13.8 | CC BY 4.0 |
| `cake` (thử nghiệm) | Cake Piper v3, 5 giọng | sherpa-onnx v1.13.8 | MIT theo model card |
| `supertonic` (thử nghiệm) | Supertonic 3, 10 kiểu giọng | sherpa-onnx v2.0.4 | OpenRAIL-M |

Kích thước APK: chưa đo (bản chính khoảng 220 MB).
Kiểm thử offline đầy đủ: xem `TESTING.md`.

## Build bằng điện thoại, không cần máy tính
Cài một lần:
1. Tạo repo trên GitHub, nên chọn **Private**.
2. Add file > Upload files > chọn file `VnTtsEngine-source.zip` > Commit changes.
3. Add file > Create new file. Ở ô tên gõ `.github/workflows/build-apk.yml`, dán toàn bộ nội dung file `build-apk.yml` đi kèm > Commit changes.
4. Tab Actions: workflow "Build APK" tự chạy. Nếu không, bấm Run workflow.

Từ lần sau chỉ cần tải lên file zip mới (Add file > Upload files). Workflow sẽ tự:
- giải nén zip, **xóa file cũ không còn trong gói**, xóa file zip, lưu lại vào repo;
- tải model và thư viện native, build bản chính `VnTts.apk` và các bản thử nghiệm;
- đưa tất cả lên mục Releases > "Bản build mới nhất".

Lưu ý:
- GitHub không cho workflow tự sửa chính nó. Nếu gói mới có `build-apk.yml` khác, log sẽ có cảnh báo, bạn dán lại nội dung mới bằng tay.
- Zip phải có `settings.gradle.kts` và thư mục `app`. Nếu thiếu, workflow dừng và không đổi gì.
- Phải commit thẳng vào nhánh `main`.

Cài APK: tải file `.apk` ở Releases (chỉ cần cài `VnTts.apk`), cho phép cài từ nguồn này. Rồi vào Cài đặt, tìm "Chuyển văn bản thành giọng nói", chọn engine "Giọng đọc tiếng Việt" "Giọng đọc tiếng Việt (Cake)" hoặc "Giọng đọc tiếng Việt (Supertonic)".

Model và thư viện native không nằm trong repo. `scripts/fetch-assets.sh` tải về lúc build và kiểm tra sha256.

## Phiên bản đang dùng
| Thành phần | Phiên bản |
|---|---|
| Android Gradle Plugin | 9.5.3 (Kotlin tích hợp sẵn) |
| Gradle | 9.9.3 |
| JDK | 17 |
| compileSdk / targetSdk / minSdk | 37 / 37 / 35 |
| Thư viện chạy model | ONNX Runtime 1.31.1 (bản chính); sherpa-onnx v1.13.8 và v2.0.4 (bản thử nghiệm) |
| Giọng offline | Valtec-TTS (CC BY-NC 4.0) |

## Cấu trúc
- `app/src/main/java/vn/tts/engine/`: phần dùng chung (VnTtsService, VoiceBackend, TextCleaner, EdgeSilenceTrimmer, các Activity bắt buộc).
- `app/src/vntts/` (bản chính), `app/src/piper/`, `app/src/cake/`, `app/src/supertonic/` (thử nghiệm): backend, `Tts.kt` (API Kotlin của sherpa-onnx, giữ nguyên package `com.k2fsa.sherpa.onnx`), thư viện native và model của từng biến thể.

- `app/src/main/java/vn/tts/engine/text/`: bộ chuẩn hóa văn bản tiếng Việt (thuần Kotlin).
- `tests/`: các chương trình kiểm thử chạy trên JVM (xem `tests/README.md`).
- `app/src/main/java/vn/tts/engine/cloud/`: client Azure và Google, mã hóa khóa bằng Keystore, bộ chia đoạn văn bản, đọc WAV.
- `scripts/prepare_piper_for_sherpa.py`: thêm metadata cho sherpa-onnx vào model Piper và sinh `tokens.txt` (không đổi trọng số).

## Nâng cấp tiếp theo (chưa làm)
- VieNeu-TTS v3 Turbo: cần xem cấu trúc ONNX trước. Chạy workflow "Build APK" bằng Run workflow, bật `inspect_vieneu`, rồi gửi báo cáo `vieneu-report.txt`.
- Chỉnh cao độ.
Lấy APK, cập nhật đè bản cũ, dọn kho: xem `HUONG_DAN_CAP_NHAT.md`. Giấy phép và ghi nguồn: xem `NOTICE.md`. Các nguồn model đã xét nhưng chưa dùng và lý do: xem `NGUON_MODEL.md`.
