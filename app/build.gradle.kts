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
        versionCode = 6
        versionName = "0.6.0"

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

// Không có dependency ngoài: chỉ dùng Android SDK và thư viện native của sherpa-onnx.
