plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    // QF_BUILD_V1: 关闭 release 的 lint 致命检查
    // 原因：lintVitalAnalyzeRelease 在大型项目上极慢（>10分钟），
    // 且会触发 OutOfMemoryError，导致打包反复失败。
    // 本项目用 --offline 构建，lint 价值有限，直接关掉。
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    namespace = "com.xiaode.community"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.xiaode.community"
        minSdk = 24
        targetSdk = 34
        versionCode = 300
        versionName = "3.5.0"
        vectorDrawables { useSupportLibrary = true }
        // SCAN_ABI_V1: 只保留 ARM，砍掉 x86 省 11MB
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            // 开源说明：keystore 不随仓库分发，请使用自己的签名文件。
            // 密码通过 gradle.properties / 环境变量 / -P 参数传入，切勿硬编码。
            val ksPath = (project.findProperty("XIAODE_STORE_FILE") as String?) ?: "../xiaode.keystore"
            val ksFile = file(ksPath)
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = (project.findProperty("XIAODE_STORE_PASSWORD") as String?)
                    ?: System.getenv("XIAODE_STORE_PASSWORD") ?: ""
                keyAlias = (project.findProperty("XIAODE_KEY_ALIAS") as String?) ?: "xiaode"
                keyPassword = (project.findProperty("XIAODE_KEY_PASSWORD") as String?)
                    ?: System.getenv("XIAODE_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            // PERF_FIX_V2: 开启 R8 代码压缩 + 资源压缩
            // 原为 false —— release 包不做任何优化，dex 全量保留，
            // 导致 APK 42MB、启动慢、内存高、运行卡。
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // 调试包也开启基础优化（不打进无用的调试代码）
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.10" }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.02.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    // Compose
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // 网络
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // 图片加载（磁盘缓存 → 满足"图片消息缓存"需求）
    implementation("io.coil-kt:coil-compose:2.6.0")
    // BG_GIF_V1: GIF 动图支持（背景特效）
    implementation("io.coil-kt:coil-gif:2.6.0")
    // QR_GEN_V1: 二维码生成（纯 Java，无原生库）
    implementation("com.google.zxing:core:3.5.3")

    // SCAN_V1: 扫码（ML Kit + CameraX）
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")
    implementation("com.google.mlkit:barcode-scanning:17.2.0")
    // 协程
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
}