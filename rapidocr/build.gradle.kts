plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.benjaminwan.ocrlibrary"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("proguard-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(files("libs/Clipper-6.4.2.jar"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.onnxruntime.android)
    implementation(libs.opencv.android)
    implementation(libs.orhanobut.logger)
}
