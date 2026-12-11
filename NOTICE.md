# Giấy phép và ghi nguồn

- **Giọng vais1000 (vi_VN-vais1000-medium)**: huấn luyện trên bộ dữ liệu VAIS-1000
  (https://ieee-dataport.org/documents/vais-1000-vietnamese-speech-synthesis-corpus),
  giấy phép CC BY 4.0. Bản Piper/ONNX lấy từ release `tts-models` của sherpa-onnx, tải lúc build. Bắt buộc ghi nguồn khi phát hành.
- **sherpa-onnx v1.13.8 và v2.0.4** (k2-fsa): Apache-2.0. File `Tts.kt` và thư viện `.so` trong `jniLibs/`.
- **espeak-ng**: GPL-3.0 (https://github.com/espeak-ng/espeak-ng). Dữ liệu `espeak-ng-data`
  và mã espeak-ng nằm trong thư viện native. Nếu phát hành APK ra ngoài, cần kiểm tra nghĩa vụ GPL
  (chưa xác minh nghĩa vụ cụ thể cho dự án này).
- **Supertonic 3** (Supertone Inc.): mã mẫu MIT; **model theo giấy phép OpenRAIL-M**
  (https://huggingface.co/Supertone/supertonic-3, có điều khoản hạn chế mục đích sử dụng, cần đọc trước khi phát hành).
  Bản ONNX int8 lấy từ release `tts-models` của sherpa-onnx, tải lúc build.
- **Cake Piper v3** (CakeByVPBank/piper-pgl-v4-vi_VN-version39_epoch39, ghim commit fc25d3f): model card ghi giấy phép MIT,
  kế thừa dòng rhasspy/piper-voices. Dữ liệu huấn luyện là giọng tổng hợp do các model giáo viên (OmniVoice, VoxCPM2) sinh ra.
  Giấy phép của dữ liệu và của các checkpoint gốc mà model được khởi tạo từ đó **chưa được tôi xác minh**; hãy đọc kỹ trước khi phát hành.
  Cần ghi nguồn: Piper TTS (Michael Hansen), rhasspy/piper-voices, OHF-Voice/piper1-gpl.
- **Azure AI Speech và Google Cloud Text-to-Speech**: dịch vụ của bên thứ ba, dùng bằng khóa API của chính bạn.
  Việc dùng tuân theo điều khoản và bảng giá của từng nhà cung cấp. Ứng dụng không kèm dịch vụ hay khóa nào.
