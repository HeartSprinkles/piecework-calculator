plugins {
    alias(libs.plugins.android.application)
    // AGP 9.x 内置 Kotlin 编译 Kotlin 源码，不再应用 kotlin-android。
    // kotlin-compose（Compose compiler）仍需显式应用；其版本 2.5.0 会把 KGP 对齐到 2.5.0。
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.chemical.piecework"
    // Miuix 0.9.5-rc06 AAR 元数据要求 minCompileSdk=37 / minCompileMinorSdk=2。
    // AGP 9.5.x 提供 minor API DSL；对应 SDK 包为 platforms;android-37.2。
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.chemical.piecework"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // minSdk 24 使用 java.time.YearMonth，需要 core library desugaring
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }
}

// 内置 Kotlin 下，jvmTarget 默认取 compileOptions.targetCompatibility（17），无需单独设置。

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Miuix：仅 -android 后缀坐标；0.9.5 图标为 miuix-icons-symbol
    implementation(libs.miuix.ui.android)
    implementation(libs.miuix.icons.symbol.android)

    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.18.1")
}
