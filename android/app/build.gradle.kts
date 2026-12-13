// App 模組建置檔：所有套件版本統一在這裡，不要各自加不同版本。
// App module build file: every library version is pinned here; do not add other versions elsewhere.
plugins {
    id("com.android.application")
}

android {
    namespace = "com.sportmap.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sportmap.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // 單元測試可以讀到 App 的版面和圖片 / Let unit tests load the app's layouts and drawables
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // 介面元件 / UI components
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
    implementation("androidx.fragment:fragment:1.8.5")

    // 呼叫後端 API / Calling the backend API
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    // Google 登入（工作包 A）/ Google sign-in (work package A)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // 兩步驟驗證的 QR Code（工作包 A）/ QR code for two-step verification (work package A)
    implementation("com.google.zxing:core:3.5.3")

    // 定位（GPS 打卡）/ Location (GPS check-in)
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // 讀照片 EXIF（照片補登）/ Read photo EXIF (photo check-in)
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // 載入圖片（日誌相簿）/ Image loading (journal photos)
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // 畫面冒煙測試：在電腦上模擬打開每個畫面，抓出會閃退的地方
    // Screen smoke tests: open every screen on the JVM to catch crashes
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1") {
        // 不需要原生執行環境（檔案很大），改用 robolectric.properties 的 LEGACY 模式
        // Native runtime is not needed (large download); LEGACY mode is set in robolectric.properties
        exclude(group = "org.robolectric", module = "nativeruntime-dist-compat")
    }
    testImplementation("androidx.test:core:1.6.1")
}

// 單元測試（Robolectric 冒煙測試）固定用 JDK 21 跑：Android Studio 內建的 JDK 25 太新，
// Robolectric 讀不懂（Unsupported class file major version 69）。電腦沒有 JDK 21 會自動下載一次。
// Unit tests (Robolectric smoke tests) always run on JDK 21: Android Studio's bundled JDK 25 is too new for
// Robolectric ("Unsupported class file major version 69"). JDK 21 is downloaded once if missing.
tasks.withType<Test>().configureEach {
    javaLauncher.set(
        project.extensions.getByType<JavaToolchainService>().launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    )
}
