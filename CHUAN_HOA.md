# Chuẩn hóa văn bản tiếng Việt cho giọng offline

Giọng offline đọc đúng hơn khi số, ngày giờ, tiền được đổi thành chữ trước. Bước này chạy hoàn toàn trên máy,
bật mặc định, tắt được bằng ô "Đọc số, ngày giờ, tiền theo tiếng Việt" ở màn hình chính.
Nút "Xem cách đọc văn bản trên" cho biết chính xác văn bản sẽ được đọc ra sao (TalkBack đọc luôn kết quả).
Giọng online (Azure, Google) tự chuẩn hóa nên không đi qua bước này.

## Những gì được xử lý
| Loại | Ví dụ | Được đọc là |
|---|---|---|
| Số nguyên | 2026; 1.500.000 | hai nghìn không trăm hai mươi sáu; một triệu năm trăm nghìn |
| Quy tắc đọc số | 21; 25; 105; 1001 | hai mươi mốt; hai mươi lăm; một trăm linh năm; một nghìn không trăm linh một |
| Số thập phân | 3,14; 0,05; 1.234,56; 1,234.56 | ba phẩy mười bốn; không phẩy không năm; một nghìn hai trăm ba mươi bốn phẩy năm mươi sáu |
| Số âm, dương | -5; +5 | âm năm; cộng năm |
| Ngày | 10/12/2026; 1-4-2026; 2026-12-10; 5/1 | ngày mười tháng mười hai năm hai nghìn không trăm hai mươi sáu; ... ngày năm tháng một |
| Tháng, năm | 12/2026; tháng 4 | tháng mười hai năm ...; tháng tư |
| Giờ | 14:30; 9h05; 8h-17h30; 9:30 AM; 08:05:09 | mười bốn giờ ba mươi phút; chín giờ không năm phút; tám giờ đến mười bảy giờ ba mươi phút; ... |
| Điện thoại | 0912 345 678; +84 912 345 678; (028) 3822 1234 | đọc từng chữ số, ngắt từng nhóm |
| Mã có từ khóa | mã OTP: 123456; số tài khoản ... | đọc từng chữ số |
| Tiền | 1.500.000đ; 100 USD; $100; 50k; 2tr5 | một triệu năm trăm nghìn đồng; một trăm đô la Mỹ; ...; năm mươi nghìn; hai triệu năm trăm nghìn |
| Phần trăm, độ | 50%; 2,5%; 25°C; -5°C | năm mươi phần trăm; ...; hai mươi lăm độ xê; âm năm độ xê |
| Đơn vị | 5km; 10 kg; 3m²; 60km/h; 8GB; 220V | năm ki lô mét; mười ki lô gam; ba mét vuông; ...; tám ghi ga bai; ... vôn |
| Khoảng, phép tính | 5-10; 10 - 5; 2+3=5; 3x4; 16:9 | năm đến mười; mười trừ năm; ... cộng ... bằng ...; ... nhân ...; ... trên ... |
| Phân số, điểm | 3/4; 8/10 | ba phần tư; tám trên mười |
| Thứ tự | thứ 2; thứ 4; hạng 1 | thứ hai; thứ tư; hạng nhất |
| Số La Mã (sau từ khóa) | thế kỷ XXI; quý IV; Chương III | hai mươi mốt; tư; ba |
| Mã chữ và số | A320; G20; COVID-19 | A ba hai không; G hai mươi; COVID mười chín |
| Số hiệu văn bản | 100/2020/NĐ-CP | một trăm trên hai nghìn không trăm hai mươi trên NĐ CP |
| Web, email | abc@gmail.com; https://vnexpress.net/tin-tuc | abc a còng gmail chấm com; vnexpress chấm net gạch chéo tin gạch ngang tuc |
| Viết tắt | TP.HCM; Q.1; P.12; SĐT; UBND; TS. | Thành phố Hồ Chí Minh; quận một; phường mười hai; số điện thoại; ... |

Quy ước: giọng miền Bắc ("linh", "nghìn", "tỷ"); số 4 sau "mươi" đọc "bốn" (hai mươi bốn), riêng tháng, thứ, phần tư đọc "tư".

## Trường hợp mơ hồ (chọn mặc định, có thể đọc chưa đúng ý)
- "1,500" đọc là số thập phân (một phẩy năm không không), theo quy ước Việt Nam. "1.500" đọc là một nghìn năm trăm.
- "3/4" không kèm từ chỉ ngày thì đọc là phân số; "ngày 3/4" hoặc "từ 3/4" đọc là ngày. Số đầu lớn hơn 12 (như 15/4) luôn là ngày.
- Dãy từ 10 chữ số liền nhau (không có từ khóa) đọc từng chữ số, nhóm ba. Dãy 4 đến 9 chữ số liền đọc như số, trừ khi đứng sau từ khóa như "mã", "OTP", "số tài khoản".
- "4g" (chữ g thường, số 2 đến 5) đọc là mạng ("bốn gờ"), các số khác đọc là gam. "5G" viết hoa đọc "năm G".
- "50k" là năm mươi nghìn; "10K" viết hoa không đổi.
- Số La Mã chỉ đổi khi đứng sau các từ như "thế kỷ", "quý", "chương", "mục", "giai đoạn".
- Khoảng "10-5" (số đầu lớn hơn, không có dấu cách) giữ nguyên các số; "10 - 5" có dấu cách đọc là "trừ".

Phát hiện chỗ đọc chưa đúng, hãy gửi lại câu gốc và cách bạn muốn đọc.
