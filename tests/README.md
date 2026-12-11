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
