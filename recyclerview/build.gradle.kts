plugins {
    id("vkmint.android.library")
    alias(libs.plugins.kotlin.serialization)
}

//recyclerview 1.4.0
//viewpager 1.1.0

android {
    namespace = "androidx.recyclerview"
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.jspecify)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.customview)
    implementation(libs.androidx.customview.poolingcontainer)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.tracing)
}