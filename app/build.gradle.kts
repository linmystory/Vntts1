plugins {
    id("com.android.application")
}

android {
    namespace = "vn.tts.engine"
    compileSdk = 37

    defaultConfig {
        applicationId = "vn.tts.engine"
        // Chỉ hỗ trợ Android 15 trở lên.
        minSdk = 35
        targetSdk = 37
        versionCode = 7
        versionName = "0.7.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    flavorDimensions += "voice"
    productFlavors {
        // Giọng Piper vais1000: nhẹ, nhanh. applicationId giữ nguyên như bản trước.
        create("piper") {
            dimension = "voice"
        }
        // Giọng Cake Piper v3 (5 giọng, MIT). Model tải từ Hugging Face lúc build.
        create("cake") {
            dimension = "voice"
            applicationIdSuffix = ".cake"
            versionNameSuffix = "-cake"
        }
        // Giọng Valtec-TTS (VITS2, 5 giọng, CC BY-NC 4.0: chỉ dùng phi thương mại). Chạy bằng ONNX Runtime.
        create("valtec") {
            dimension = "voice"
            applicationIdSuffix = ".valtec"
            versionNameSuffix = "-valtec"
        }
        // Giọng Supertonic 3: model lớn hơn. Cài song song được với bản Piper để nghe so sánh.
        create("supertonic") {
            dimension = "voice"
            applicationIdSuffix = ".supertonic"
            versionNameSuffix = "-supertonic"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // Model nằm trong assets, không nén để nạp nhanh và đỡ tốn RAM.
        noCompress += listOf("onnx", "txt", "json")
    }
}

dependencies {
    // Chỉ biến thể valtec cần ONNX Runtime (bản Java và native). Các biến thể khác dùng thư viện native của sherpa-onnx.
    add("valtecImplementation", "com.microsoft.onnxruntime:onnxruntime-android:1.31.1")
}

// Ký bằng khóa cố định khi workflow cung cấp (giúp cài đè bản mới lên bản cũ mà không cần gỡ).
// Không có biến môi trường thì không làm gì: vẫn ký bằng khóa debug mặc định như trước.
val vnttsKeystore: String? = System.getenv("VNTTS_KEYSTORE")?.takeIf { it.isNotEmpty() }
if (vnttsKeystore != null) {
    android {
        signingConfigs {
            create("shared") {
                storeFile = file(vnttsKeystore)
                storePassword = System.getenv("VNTTS_KEYSTORE_PASSWORD")
                keyAlias = "vntts"
                keyPassword = System.getenv("VNTTS_KEYSTORE_PASSWORD")
            }
        }
        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("shared")
            }
        }
    }
}
