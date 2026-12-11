# Hướng dẫn bật giọng online (Azure, Google Cloud)

Giọng online là tùy chọn. Mặc định ứng dụng chỉ dùng giọng offline và không gửi gì ra ngoài.
Khi bật, mọi văn bản được đọc (kể cả tin nhắn, mã OTP) sẽ gửi tới nhà cung cấp bạn chọn.
Nếu mạng lỗi hoặc chậm, ứng dụng tự đọc bằng giọng offline.

**Không gửi khóa API, Gmail hay mật khẩu cho ai khác, kể cả người hỗ trợ.** Khóa chỉ nhập trong ứng dụng,
được mã hóa bằng Android Keystore và không rời khỏi điện thoại.

## Azure AI Speech
1. Tạo tài khoản Azure, vào Azure portal, tạo tài nguyên "Speech", chọn vùng, gói miễn phí F0 nếu có.
2. Mở tài nguyên, vào "Keys and Endpoint", chép "Key 1" và tên vùng (ví dụ `southeastasia`).
3. Trong ứng dụng: Cài đặt giọng online, dán khóa vào "Khóa Azure", nhập vùng, giữ tên giọng mặc định
   `vi-VN-HoaiMyNeural` (nữ) hoặc đổi thành `vi-VN-NamMinhNeural` (nam).
4. Chọn "Ưu tiên Azure", bấm "Lưu cài đặt", rồi bấm "Thử Azure". Phải nghe thấy tiếng.
5. Muốn đổi giọng: bấm "Tải danh sách giọng Azure để chọn". App tải danh sách giọng vi-VN từ Azure, bạn chọn một giọng và nghe thử ngay. Giọng được chọn tự lưu; nhớ bấm "Lưu cài đặt" để bật chế độ Azure.

## Google Cloud Text-to-Speech
1. Vào console.cloud.google.com, tạo dự án, gắn tài khoản thanh toán, bật API "Cloud Text-to-Speech".
2. APIs & Services, Credentials, tạo API key. Hạn chế khóa chỉ dùng cho API Text-to-Speech.
3. Trong ứng dụng: dán khóa vào "Khóa API Google". Tên giọng mặc định `vi-VN-Chirp3-HD-Kore`.
   Các tên khác có dạng `vi-VN-Chirp3-HD-<tên>`, ví dụ Aoede, Leda (nữ), Charon, Puck (nam).
4. Chọn "Ưu tiên Google Cloud", Lưu, rồi bấm "Thử Google".
5. Muốn đổi giọng: bấm "Tải danh sách giọng Google để chọn" (hiện đủ giọng vi-VN của tài khoản bạn, xếp Chirp 3 HD lên đầu), chọn một giọng và nghe thử ngay.

## An toàn và chi phí
- Đặt cảnh báo ngân sách (budget alert) ngay sau khi tạo tài khoản.
- Lộ khóa thì tạo khóa mới và xóa khóa cũ trên trang của nhà cung cấp, rồi bấm "Xóa tất cả khóa đã lưu" trong ứng dụng.
- Tốc độ đọc: Azure bị giới hạn trong khoảng 0,5 đến 2 lần, Google từ 0,25 đến 4 lần. Ngoài khoảng đó ứng dụng giữ mức biên.
- Sau một lỗi online, ứng dụng dùng giọng offline trong 20 giây (60 giây nếu lỗi khóa) rồi thử lại.
