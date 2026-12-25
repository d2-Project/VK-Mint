@file:Suppress("UnstableApiUsage")

plugins {
    id("vkmint.android.application")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.ragnarok.filegallery"

    defaultConfig {
        applicationId = "dev.ragnarok.filegallery"
    }
}

dependencies {
    implementation(fileTree("../compiled_native") { include("*.jar", "*.aar") })
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.guava)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.vectordrawable)
    implementation(libs.androidx.emoji2)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.customview)
    implementation(libs.androidx.customview.poolingcontainer)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.exifinterface)
    //implementation(project(":native"))
    implementation(project(":vkmint_common"))
    implementation(project(":picasso3"))
    implementation(project(":recyclerview"))
    implementation(project(":material"))
    implementation(project(":preference"))
    implementation(project(":camera2"))
    implementation(libs.okhttp)
    //implementation(libs.okhttp.logginginterceptor)
    implementation(libs.okio)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.coordinatorlayout)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.savedstate)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.errorprone.annotations)

    modules {
        module("com.google.guava:listenablefuture") {
            replacedBy("com.google.guava:guava", "listenablefuture is part of guava")
        }
    }
}
