@file:Suppress("UnstableApiUsage")

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal fun Project.libsCatalog(): VersionCatalog =
    extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.versionString(alias: String): String =
    findVersion(alias).get().requiredVersion

internal fun VersionCatalog.versionInt(alias: String): Int =
    versionString(alias).toInt()

internal fun VersionCatalog.isDevelopBuild(): Boolean =
    versionString("developerBuild").toBoolean()

internal fun Project.configureCommonAndroid(extension: CommonExtension) {
    val libs = libsCatalog()
    extension.compileSdk {
        version = release(libs.versionInt("appCompileSDK")) {
            minorApiLevel = libs.versionInt("appCompileSDKMinor")
        }
    }
    extension.buildToolsVersion = libs.versionString("appBuildTools")
    extension.compileOptions.apply {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        encoding = "utf-8"
    }
}

internal fun Project.configureKotlinJvm21(freeCompilerArgs: Set<String> = emptySet()) {
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            if (freeCompilerArgs.isNotEmpty()) {
                this.freeCompilerArgs.addAll(freeCompilerArgs)
            }
        }
    }
}

internal fun Provider<String>.quoted(): String = "\"${get()}\""
