plugins {
    id("vkmint.android.library")
    alias(libs.plugins.devtools.ksp)
}

//1.7.0

android {
    namespace = "androidx.camera"

    lint {
        enable.add("CameraXQuirksClassDetector")
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            setOf(
                "-jvm-default=no-compatibility",
                "-Xwarning-level=RETURN_VALUE_NOT_USED:disabled"
            )
        )
    }
}

ksp {
    arg("dagger.fastInit", "enabled")
    arg("dagger.fullBindingGraphValidation", "ERROR")
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.jspecify)
    compileOnly(libs.checkerqual)
    compileOnly(libs.auto.value.annotations)
    implementation(libs.guava)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.backported.fixes)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.tracing)
    implementation(libs.androidx.media3.muxer)
    implementation(libs.errorprone.annotations)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.kotlinx.atomicfu)
    implementation(libs.dagger)
    annotationProcessor(libs.auto.value)

    ksp(libs.daggerCompiler)

    modules {
        module("com.google.guava:listenablefuture") {
            replacedBy("com.google.guava:guava", "listenablefuture is part of guava")
        }
    }
}