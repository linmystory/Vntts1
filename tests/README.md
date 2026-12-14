# Kiểm thử trên JVM

Các chương trình này không cần Android. Cần `kotlinc` (đã dùng 2.5.0) và JDK 17.
Chúng được dùng để kiểm tra bộ chuẩn hóa tiếng Việt, client Azure/Google (qua máy chủ HTTP giả), bộ phân tích JSON.

Biên dịch mã nguồn thuần JVM rồi chạy từng bài:

    SRC=app/src/main/java/vn/tts/engine
    kotlinc -jvm-target 17 $SRC/text/*.kt -d out_text
    kotlinc -classpath out_text tests/NormTests.kt -d out_norm && java -cp out_norm:out_text:<kotlin-stdlib.jar> NormTestsKt

    kotlinc -jvm-target 17 $(ls $SRC/cloud/*.kt | grep -v -e SecretBox -e CloudSettings) -d out_cloud
    kotlinc -classpath out_cloud tests/CloudTests.kt -d out_c && java -cp out_c:out_cloud:<kotlin-stdlib.jar> CloudTestsKt
    kotlinc -classpath out_cloud tests/JsonTests.kt -d out_j && java -cp out_j:out_cloud:<kotlin-stdlib.jar> JsonTestsKt

`JsonTests.kt` đọc `tests/json_cases.txt` (đường dẫn trong mã trỏ tới thư mục làm việc của người viết, sửa lại cho khớp).
Kết quả mong đợi: `lỗi=0` và `failures=0`.

## Valtec (thư mục `tests/valtec/`)
Cần thêm môi trường Python tham chiếu: `pip install viphoneme vinorm underthesea eng_to_ipa onnxruntime numpy soundfile`
(vinorm dùng module `imp` đã bị gỡ khỏi Python 3.12, cần một tệp `imp.py` thay thế nhỏ), và tệp `inference.py` cùng 5 file model lấy từ thư mục `deployments` của repo Valtec.
- `SylTest.kt`: so hàm chuyển âm tiết với viphoneme trên khoảng 160 nghìn từ. Kết quả đã đạt: 0 lệch.
- `ref_g2p.py` rồi `G2pTest.kt`: so chuỗi ID âm vị trên 361 câu. Đã đạt: 61 trên 61 câu thật khớp, 297 trên 300 câu ngẫu nhiên khớp (ba câu lệch do bộ tách từ underthesea trên văn bản vô nghĩa).
- `dump_math.py` rồi `MathTest.kt`: so phần toán (thời lượng, giãn khung, lấy mẫu) với numpy trên 72 ca lấy từ đầu ra thật của model. Đã đạt: lệch tối đa 5e-7.
Đường dẫn trong mã trỏ tới thư mục làm việc của người viết, cần sửa lại cho khớp.
