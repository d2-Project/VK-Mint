plugins {
    id("vkmint.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.vkmint.common"

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            listOf(
                "-opt-in=kotlin.contracts.ExperimentalContracts",
                "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
                "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
                "-opt-in=kotlinx.serialization.internal.CoreFriendModuleApi",
                "-opt-in=kotlinx.serialization.SealedSerializationApi",
                "-opt-in=kotlinx.serialization.InternalSerializationApi",
                "-opt-in=kotlin.RequiresOptIn",
                "-opt-in=kotlin.ExperimentalStdlibApi"
            )
        )
    }
}

dependencies {
    compileOnly(fileTree("../compiled_native") { include("*.jar", "*.aar") })
    compileOnly(libs.okhttp)
    compileOnly(libs.androidx.media3.exoplayer)
    compileOnly(libs.guava)
    compileOnly(libs.errorprone.annotations)
    compileOnly(project(":camera2"))
    implementation(libs.okio)
    implementation(libs.kotlinx.serialization.core)
    implementation(project(":picasso3"))
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.customview)
    implementation(libs.androidx.coordinatorlayout)
    implementation(project(":recyclerview"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(project(":material"))
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.dynamicanimation)
}