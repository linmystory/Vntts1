# Kiểm thử chạy offline

Kiểm thử bản chính `VnTts.apk` trước. Các bản thử nghiệm (piper, cake, supertonic) cài riêng nếu bạn muốn so sánh.

## 1. Cài và bật engine
1. Cài APK. Mở app một lần để hệ thống nhận engine.
2. Cài đặt > tìm "Chuyển văn bản thành giọng nói" > chọn engine của biến thể đang thử.
3. Nghe thử bằng nút "Nghe ví dụ" của hệ thống.

## 2. Bật chế độ máy bay (kiểm tra thật sự offline)
1. Bật chế độ máy bay, tắt Wi-Fi và dữ liệu di động.
2. Mở app, bấm "Đọc thử". Phải có tiếng. Nếu im lặng hoặc báo "Engine không nạp được giọng tiếng Việt", ghi lại và gửi tôi log.
3. Đóng hẳn app (vuốt khỏi danh sách gần đây), bật TalkBack, vuốt qua vài mục. Phải đọc được.

## 3. Danh sách kiểm tra nghe
| Câu thử | Cần chú ý |
|---|---|
| Xin chào, đây là giọng đọc tiếng Việt. | Rõ từng âm tiết, đủ dấu thanh |
| Hôm nay trời đẹp, chúng ta cùng đi dạo công viên nhé. | Nhịp và ngắt câu tự nhiên |
| Ngày 10 tháng 12 năm 2026, lúc 14 giờ 30 phút. | Số có bị đọc sai? (chưa có chuẩn hóa số) |
| Giá 1.500.000 đồng. | Đọc số tiền |
| Một đoạn dài khoảng 5 câu | Không bị đứt giữa chừng, không lặp |

## 4. Với TalkBack
- Chuyển nhanh qua nhiều mục liên tiếp: giọng có bị trễ hoặc chồng tiếng không?
- Tăng tốc độ đọc trong cài đặt chuyển văn bản thành giọng nói: giọng còn rõ không?
- Nghe lần đầu sau khi khởi động máy: bao lâu mới có tiếng đầu tiên? (lần đầu phải nạp model)

## 5. Ghi lại để so sánh
Với mỗi biến thể ghi: độ rõ (1 đến 5), độ tự nhiên (1 đến 5), độ trễ lần đầu, độ trễ các lần sau, giọng nào dễ nghe nhất.
Nếu gặp lỗi, gửi log: Cài đặt nhà phát triển > báo cáo lỗi, hoặc chụp màn hình thông báo trong app.

## 6. Kiểm thử giọng online (nếu bạn bật)
1. Làm theo `HUONG_DAN_ONLINE.md`, nhập khóa, bấm "Thử Azure" hoặc "Thử Google". Phải nghe thấy tiếng và thấy dòng "hoạt động".
2. Chọn chế độ online, bấm "Đọc thử" ở màn hình chính. Giọng phải là giọng online.
3. Bật chế độ máy bay rồi đọc lại. Phải tự quay về giọng offline, có tiếng, không im lặng quá vài giây.
   Các lần đọc sau trong 20 giây đầu phải dùng offline ngay.
4. Nhập khóa sai cố ý. Dòng trạng thái phải báo "HTTP 401" hoặc "403", và ứng dụng vẫn đọc được bằng offline.
5. Đọc một đoạn dài, bấm dừng giữa chừng: tiếng phải dừng nhanh.
6. Với TalkBack: vuốt nhanh qua nhiều mục khi đang dùng online. Ghi lại độ trễ so với giọng offline.

## 7. Kiểm thử chuẩn hóa số, ngày giờ (giọng offline)
1. Ở màn hình chính, nhập từng câu dưới đây, bấm "Xem cách đọc văn bản trên" (nghe TalkBack đọc kết quả), rồi bấm "Đọc thử".
2. Câu thử:
   - Hôm nay là ngày 10/12/2026, lúc 14:30.
   - Gọi 0912 345 678 trước 17h30 ngày 5/1.
   - Tổng cộng 1.500.000đ, giảm 15%, nhiệt độ 25°C.
   - Chuyến bay VN123, hành lý 20kg, cách 5km.
   - Mã OTP: 123456. Thứ 2 tuần sau, thế kỷ XXI, quý IV.
3. Tắt ô "Đọc số, ngày giờ, tiền theo tiếng Việt" rồi đọc lại cùng câu để so sánh cách đọc của giọng gốc.
4. Ghi lại câu nào đọc chưa đúng ý và cách bạn muốn nghe. Các trường hợp mơ hồ đã biết nằm trong `CHUAN_HOA.md`.

## 8. Kiểm thử chọn giọng online từ danh sách
1. Nhập khóa (và vùng, nếu dùng Azure), bấm "Tải danh sách giọng Azure để chọn" hoặc "... Google ...".
2. Một hộp thoại hiện danh sách giọng tiếng Việt kèm giới tính và loại giọng. Chọn một giọng.
3. App tự lưu giọng và phát thử. Nếu không nghe thấy tiếng, đọc dòng trạng thái bên dưới.
4. Thử khóa sai: phải báo "HTTP 401" hoặc "403", không treo.

## 9. Kiểm thử giọng Valtec trong bản chính
1. Cài `VnTts.apk`. Lần đầu mở sẽ chép model ra bộ nhớ và nạp bốn model ONNX, có thể mất vài giây. Lần đọc đầu tiên sau khi khởi động máy chậm hơn các lần sau.
2. Bật chế độ máy bay, bấm "Đọc thử". Phải có tiếng.
3. Dùng "Chọn giọng offline" để nghe 5 giọng: nữ Bắc, nữ Nam, nam Bắc (1), nam Nam, nam Bắc (2).
4. Đọc các câu ở mục 7 (có số, ngày giờ). Ghi lại từ nào đọc sai, nhất là từ tiếng Anh (ví dụ Facebook, WiFi): bộ chuyển chữ sang âm của bản này chỉ biết khoảng 300 từ tiếng Anh thông dụng.
5. Đọc một đoạn dài vài câu: app đọc từng câu một, giữa các câu có khoảng nghỉ. Ghi lại độ trễ trước khi có tiếng đầu tiên (đo trên máy của bạn).
6. Nếu máy báo thiếu bộ nhớ hoặc app bị tắt, ghi lại tên máy và dung lượng RAM để tôi tính chuyện giảm kích thước model.

## 10. Kiểm thử cập nhật đè
1. Đã thêm secrets khóa ký (xem `HUONG_DAN_CAP_NHAT.md`) và build xong lần thứ nhất, gỡ bản cũ, cài bản mới.
2. Build lần thứ hai (chạy lại workflow). Tải APK mới và cài đè lên bản đang có.
3. Phải cài được mà không báo xung đột, và cài đặt giọng, khóa API đã nhập vẫn còn.

## 11. Kiểm thử bản chính gộp (VnTts.apk)
1. Cài `VnTts.apk`, mở ứng dụng. Màn hình có bốn phần: giọng offline, giọng online, nghe thử, hệ thống.
2. Phần 1: bấm "Chọn giọng offline", chọn một trong 5 giọng. App đọc thử ngay giọng vừa chọn. Dòng đầu màn hình cho biết giọng đang dùng.
3. Phần 2: nhập khóa ở "Nhập khóa API", rồi bấm "Chọn giọng online từ danh sách". Chọn dịch vụ (nếu có cả hai), chọn giọng, nghe thử.
4. Bật chế độ máy bay: ứng dụng vẫn đọc được bằng giọng offline dù đang chọn giọng online.
5. Vào Cài đặt chuyển văn bản thành giọng nói của máy, chọn engine "Giọng đọc tiếng Việt" làm engine mặc định, rồi bật TalkBack thử.
6. Nếu có lỗi hoặc đọc chậm: bấm "Chẩn đoán", chờ báo cáo, bấm "Sao chép", rồi dán báo cáo gửi cho người hỗ trợ.
   Báo cáo có thời gian nạp giọng, tốc độ xử lý các câu gần đây (RTF càng nhỏ càng nhanh, trên 1 là chậm hơn thời gian thực), số nhân CPU và RAM.
   Báo cáo không chứa khóa API hay nội dung bạn đã nghe.
