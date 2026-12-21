# Các nguồn model đã xét và kết luận

Tiêu chí: giấy phép mã nguồn mở hợp lệ, chạy offline trên điện thoại, tải được và nối được vào engine hiện có.
Ngày kiểm tra: 10/12/2026. Mọi kết luận dưới đây dựa trên trang chính thức của từng nguồn tại thời điểm đó.

## Đang dùng trong ứng dụng
| Biến thể | Model | Giấy phép |
|---|---|---|
| piper | vais1000 (Piper) | CC BY 4.0 |
| cake | Cake Piper v3 (5 giọng) | MIT theo model card (dữ liệu và checkpoint gốc chưa xác minh) |
| supertonic | Supertonic 3 int8 (10 giọng) | mã MIT, model OpenRAIL-M |
| vntts (bản chính) | Valtec-TTS (5 giọng) | CC BY-NC 4.0 (chỉ phi thương mại). Đã tích hợp sau khi bạn xác nhận chỉ dùng cá nhân hoặc chia sẻ miễn phí |

## Nguồn đã xét thêm
| Nguồn | Giấy phép | Kết luận |
|---|---|---|
| Valtec-TTS. Địa chỉ bạn đưa (github.com/valtecAI/Valtec-TTS) trả về 404. Repo thật là github.com/tronghieuit/v-tts (trước đây tên valtec-tts) | **CC BY-NC 4.0, chỉ dùng phi thương mại**, dùng thương mại cần văn bản cho phép | Không phải mã nguồn mở, nhưng đã được tích hợp theo yêu cầu của bạn (xem bản chính `vntts`). Kỹ thuật hợp: VITS2 74,8 triệu tham số, 5 giọng Bắc và Nam, có xuất ONNX và hướng dẫn Android (ONNX Runtime Mobile, khoảng 185 MB). File model nằm ngay trong thư mục Android của repo GitHub nên tải được. Bộ chuyển chữ sang âm đã được viết lại bằng Kotlin và kiểm chứng với bản gốc (xem `tests/valtec/`) |
| acut-piper-vietnamese (vongocanhthi, Hugging Face) | Ghi "other", không có văn bản giấy phép, không nêu dữ liệu huấn luyện | Không đạt tiêu chí. Có 2 giọng Piper medium (`giong_nu_pho_thong`, `thanh_nien_tu_tin`), tác giả ghi đây là kho lưu trữ, không dùng trong sản phẩm hiện tại. Định dạng Piper nên nối vào engine dễ (giống biến thể cake) nếu tác giả làm rõ giấy phép |
| NTT123/vietnamese-tts. Địa chỉ bạn đưa trả về 404. Repo gần nhất là github.com/NTT123/vietTTS | MIT (mã nguồn) | README chỉ có tiêu đề, không nhắc LightSpeech. Bản v0.4.1 chỉ có mã nguồn, không có trọng số hay ONNX. Giấy phép dữ liệu huấn luyện không được nêu. Không có gì để tải và tích hợp |
| viXTTS (capleaf, Hugging Face) | **Coqui Public Model License, chỉ dùng phi thương mại** | Không đạt tiêu chí. Là bản tinh chỉnh của XTTS-v2 (mô hình sinh tuần tự lớn), không có đường chạy cho điện thoại. Tác giả ghi hiệu năng kém với câu dưới 10 từ, đúng loại chuỗi ngắn TalkBack hay đọc |

## Cách thêm một model Piper khác (khi giấy phép đã rõ)
1. Có file `.onnx` và `.onnx.json` của model, kiểm tra số giọng và `phoneme_type` là `espeak`.
2. Chạy `scripts/prepare_piper_for_sherpa.py --onnx ... --json ... --out-dir ...` để thêm metadata và sinh `tokens.txt`.
3. Chép `model.onnx`, `tokens.txt` và thư mục `espeak-ng-data` vào một thư mục assets mới, sao chép backend của biến thể `cake` rồi đổi tên thư mục, số giọng và nhãn giọng.
