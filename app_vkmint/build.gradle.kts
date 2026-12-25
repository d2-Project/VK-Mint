@file:Suppress("UnstableApiUsage")

plugins {
    id("vkmint.android.application")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.gms.services)
}

fun Provider<String>.commaString() = "\"${this.get()}\""

android {
    namespace = "com.vkmint.android"

    defaultConfig {
        buildConfigField("String", "FAKE_ABI", libs.versions.fakeAbi.commaString())
        buildConfigField("String", "FAKE_DEVICE", libs.versions.fakeDevice.commaString())
        buildConfigField("int", "VK_API_GROUP_ADMIN_APP_ID", libs.versions.vkGroupAdminAppId.get())
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    flavorDimensions.add("type")
    productFlavors {
        create("vkmint") {
            applicationId = "com.vkmint.android"
            dimension = "type"
            buildConfigField("int", "VK_API_APP_ID", libs.versions.vkAppId.get())
            buildConfigField("int", "DEFAULT_ACCOUNT_TYPE", "1") //VK_ANDROID
            buildConfigField(
                "String",
                "VK_CLIENT_SECRET",
                libs.versions.vkClientSecret.commaString()
            )
        }
        create("kate") {
            applicationId = "com.vkmint.android_kate"
            dimension = "type"
            buildConfigField("int", "VK_API_APP_ID", libs.versions.kateAppId.get())
            buildConfigField("int", "DEFAULT_ACCOUNT_TYPE", "3") //KATE
            buildConfigField(
                "String",
                "VK_CLIENT_SECRET",
                libs.versions.kateClientSecret.commaString()
            )
        }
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
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.exifinterface)
    implementation(libs.firebase.datatransport)
    implementation(libs.firebase.messaging) {
        exclude("com.google.firebase", "firebase-installations")
    }
    //implementation(project(":native"))
    implementation(project(":vkmint_common"))
    implementation(project(":firebase-installations"))
    implementation(project(":picasso3"))
    implementation(project(":image"))
    implementation(project(":recyclerview"))
    implementation(project(":material"))
    implementation(project(":preference"))
    implementation(project(":camera2"))
    implementation(libs.okhttp)
    //implementation(libs.okhttp.logginginterceptor)
    implementation(libs.okio)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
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
    implementation(libs.gms.base)
    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    //implementation("com.vk.id.captcha:vkid-captcha:0.0.5")

    modules {
        module("com.google.guava:listenablefuture") {
            replacedBy("com.google.guava:guava", "listenablefuture is part of guava")
        }
    }
}
