# VnTtsEngine 0.7.0

Android TTS engine tiếng Việt chạy ngoại tuyến. **Chỉ hỗ trợ Android 15 trở lên** (minSdk 35).
Một mã nguồn, bốn biến thể giọng, build ra bốn APK cài song song được để nghe so sánh:

| Biến thể | Giọng | sherpa-onnx | Giấy phép model |
|---|---|---|---|
| `piper` | vais1000 (1 giọng nữ Bắc) | v1.13.8 | CC BY 4.0 |
| `cake` | Cake Piper v3 (5 giọng: 4 nữ, 1 nam; Bắc và Nam) | v1.13.8 | MIT (theo model card), xem `NOTICE.md` |
| `valtec` | Valtec-TTS (VITS2, 5 giọng: nữ Bắc, nữ Nam, nam Bắc x2, nam Nam) | ONNX Runtime 1.31.1 | **CC BY-NC 4.0, chỉ dùng phi thương mại** |
| `supertonic` | Supertonic 3 int8 (10 kiểu giọng, mã `vi`) | v2.0.4 | OpenRAIL-M |

Biến thể có nhiều giọng (cake, supertonic) có nút "Giọng trước / Giọng sau" trong app.
Kích thước APK: chưa đo.

Biến thể `cake` (Hugging Face) và `valtec` (khoảng 173 MB từ GitHub) tải model riêng lúc build. Nếu bước đó lỗi, các APK còn lại vẫn được tạo.
**Valtec chỉ dùng cá nhân hoặc chia sẻ miễn phí**, xem `NOTICE.md`.
Kiểm thử offline đầy đủ: xem `TESTING.md`.

## Chuẩn hóa tiếng Việt (giọng offline)
Đọc đúng số, ngày giờ, tiền, đơn vị, số điện thoại... Xem `CHUAN_HOA.md`.

## Giọng online (tùy chọn, tắt mặc định)
Có thể nối thêm Azure AI Speech hoặc Google Cloud (Chirp 3 HD) bằng khóa API của bạn. Xem `HUONG_DAN_ONLINE.md`. App tải danh sách giọng tiếng Việt từ dịch vụ để bạn chọn và nghe thử ngay.
Ứng dụng khai báo quyền INTERNET nhưng không gửi gì cho tới khi bạn tự bật và nhập khóa.

## Build bằng điện thoại, không cần máy tính
Cài một lần:
1. Tạo repo trên GitHub, nên chọn **Private**.
2. Add file > Upload files > chọn file `VnTtsEngine-source.zip` > Commit changes.
3. Add file > Create new file. Ở ô tên gõ `.github/workflows/build-apk.yml`, dán toàn bộ nội dung file `build-apk.yml` đi kèm > Commit changes.
4. Tab Actions: workflow "Build APK" tự chạy. Nếu không, bấm Run workflow.

Từ lần sau chỉ cần tải lên file zip mới (Add file > Upload files). Workflow sẽ tự:
- giải nén zip, **xóa file cũ không còn trong gói**, xóa file zip, lưu lại vào repo;
- tải model và thư viện native, build các APK (`app-piper-debug.apk`, `app-supertonic-debug.apk`, `app-cake-debug.apk`);
- đưa tất cả lên mục Releases > "Bản build mới nhất".

Lưu ý:
- GitHub không cho workflow tự sửa chính nó. Nếu gói mới có `build-apk.yml` khác, log sẽ có cảnh báo, bạn dán lại nội dung mới bằng tay.
- Zip phải có `settings.gradle.kts` và thư mục `app`. Nếu thiếu, workflow dừng và không đổi gì.
- Phải commit thẳng vào nhánh `main`.

Cài APK: tải file `.apk` ở Releases (có thể cài cả ba), cho phép cài từ nguồn này. Rồi vào Cài đặt, tìm "Chuyển văn bản thành giọng nói", chọn engine "Giọng đọc tiếng Việt" "Giọng đọc tiếng Việt (Cake)" hoặc "Giọng đọc tiếng Việt (Supertonic)".

Model và thư viện native không nằm trong repo. `scripts/fetch-assets.sh` tải về lúc build và kiểm tra sha256.

## Phiên bản đang dùng
| Thành phần | Phiên bản |
|---|---|
| Android Gradle Plugin | 9.5.3 (Kotlin tích hợp sẵn) |
| Gradle | 9.9.3 |
| JDK | 17 |
| compileSdk / targetSdk / minSdk | 37 / 37 / 35 |
| sherpa-onnx (native + Kotlin API) | v1.13.8 (piper, cake), v2.0.4 (supertonic), không dùng (valtec: ONNX Runtime 1.31.1) |
| Giọng | vais1000 (CC BY 4.0); Cake Piper v3 (MIT); Valtec (CC BY-NC 4.0); Supertonic 3 (OpenRAIL-M) |

## Cấu trúc
- `app/src/main/java/vn/tts/engine/`: phần dùng chung (VnTtsService, VoiceBackend, TextCleaner, EdgeSilenceTrimmer, các Activity bắt buộc).
- `app/src/piper/`, `app/src/cake/`, `app/src/supertonic/`, `app/src/valtec/`: backend, `Tts.kt` (API Kotlin của sherpa-onnx, giữ nguyên package `com.k2fsa.sherpa.onnx`), thư viện native và model của từng biến thể.

- `app/src/main/java/vn/tts/engine/text/`: bộ chuẩn hóa văn bản tiếng Việt (thuần Kotlin).
- `tests/`: các chương trình kiểm thử chạy trên JVM (xem `tests/README.md`).
- `app/src/main/java/vn/tts/engine/cloud/`: client Azure và Google, mã hóa khóa bằng Keystore, bộ chia đoạn văn bản, đọc WAV.
- `scripts/prepare_piper_for_sherpa.py`: thêm metadata cho sherpa-onnx vào model Piper và sinh `tokens.txt` (không đổi trọng số).

## Nâng cấp tiếp theo (chưa làm)
- VieNeu-TTS v3 Turbo: cần xem cấu trúc ONNX trước. Chạy workflow "Build APK" bằng Run workflow, bật `inspect_vieneu`, rồi gửi báo cáo `vieneu-report.txt`.
- Chỉnh cao độ.
Lấy APK, cập nhật đè bản cũ, dọn kho: xem `HUONG_DAN_CAP_NHAT.md`. Giấy phép và ghi nguồn: xem `NOTICE.md`. Các nguồn model đã xét nhưng chưa dùng và lý do: xem `NGUON_MODEL.md`.
