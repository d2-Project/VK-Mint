plugins {
    id("vkmint.android.library")
}

android {
    namespace = "com.squareup.picasso3"

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.core)
    implementation(libs.okhttp)
    implementation(libs.okio)
}