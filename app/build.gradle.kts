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
        versionCode = 8
        versionName = "0.8.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    flavorDimensions += "voice"
    productFlavors {
        // Ứng dụng chính, cài một lần: giọng offline Valtec (5 giọng, ONNX Runtime) và giọng online (Azure, Google).
        // Valtec theo giấy phép CC BY-NC 4.0, chỉ dùng phi thương mại.
        create("vntts") {
            dimension = "voice"
        }
        // Các bản thử nghiệm riêng lẻ (cài song song được với bản chính để so sánh).
        create("piper") {
            dimension = "voice"
            applicationIdSuffix = ".piper"
            versionNameSuffix = "-piper"
        }
        create("cake") {
            dimension = "voice"
            applicationIdSuffix = ".cake"
            versionNameSuffix = "-cake"
        }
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
    // Chỉ bản chính (vntts) cần ONNX Runtime (bản Java và native). Các biến thể khác dùng thư viện native của sherpa-onnx.
    add("vnttsImplementation", "com.microsoft.onnxruntime:onnxruntime-android:1.31.1")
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
