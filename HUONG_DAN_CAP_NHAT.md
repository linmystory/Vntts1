# Lấy APK và cập nhật ứng dụng

## Lấy file APK ở đâu
Cách dễ nhất: mở trang kho trên GitHub, vào **Releases**, chọn bản **"Bản build mới nhất"** (tên thẻ `latest-build`).
Các file `.apk` nằm ngay đó, bấm để tải, **không cần giải nén**:
**`VnTts.apk`** là bản chính, chỉ cần cài file này. Các file `VnTts-thu-nghiem-*.apk` là bản thử nghiệm, không cần cài.
Địa chỉ trực tiếp có dạng `https://github.com/<tài-khoản>/<tên-kho>/releases/download/latest-build/VnTts.apk`.

Nếu bạn tải từ mục **Actions** (artifact `VnTtsEngine-apk`), đó là một file zip. Bản workflow cũ xếp các APK vào thư mục con
(`vntts/debug/app-vntts-debug.apk`, `piper/debug/...`), nên giải nén chỉ thấy tên các thư mục giọng. Bản mới đã bỏ thư mục con:
giải nén là thấy ngay các file `.apk`.

## Vì sao không cài đè được bản mới lên bản cũ
Mặc định mỗi lần build, máy chủ GitHub tạo một khóa ký debug mới, nên mỗi bản APK có chữ ký khác nhau.
Android từ chối cài đè khi chữ ký khác ("Ứng dụng chưa được cài đặt"). Phải gỡ bản cũ trước, mất cài đặt và khóa API đã nhập.
Để cài đè được, hãy dùng một khóa ký cố định (làm một lần):

1. Mở kho trên GitHub, **Settings**, **Secrets and variables**, **Actions**, **New repository secret**.
2. Tạo secret tên `KEYSTORE_BASE64`, giá trị là toàn bộ nội dung file `khoa-ky-base64.txt` (một dòng dài).
3. Tạo secret tên `KEYSTORE_PASSWORD`, giá trị là nội dung file `khoa-ky-mat-khau.txt`.
4. Vào **Actions**, chạy lại workflow "Build APK" (Run workflow).
5. Lần đầu sau khi bật khóa cố định, gỡ bản cũ một lần rồi cài bản mới. Từ các lần sau, cài đè được.

Log của workflow in "dấu vân tay chứng chỉ ký" (SHA-256) của từng APK. Hai bản cùng dấu vân tay thì cài đè lên nhau được.
Nếu dòng này là `CN = Android Debug` thì đang dùng khóa debug tạo mới.

**Giữ bí mật hai file khóa**, không đưa vào kho, và xóa chúng khỏi điện thoại sau khi đã tạo secrets.
Ai có khóa thì ký được bản "cập nhật" giả cài đè lên ứng dụng của bạn. Mất khóa thì tạo khóa mới và gỡ cài đặt một lần.

## Dọn kho
- File `.github/workflows/giai-nen-zip.yml` nếu còn và **trống** thì xóa đi (GitHub báo lỗi workflow). Việc giải nén zip đã nằm sẵn trong `build-apk.yml`.
- Zip tải lên phải có `settings.gradle.kts` và thư mục `app`, nếu thiếu workflow dừng và không đổi gì.
