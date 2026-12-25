@file:Suppress("UnstableApiUsage")

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class VkmintAndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            val libs = libsCatalog()
            val isDevelop = libs.isDevelopBuild()
            val isReleaseBuild =
                gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }

            extensions.configure<ApplicationExtension> {
                configureCommonAndroid(this)
                ndkVersion = libs.versionString("appNdk")

                buildFeatures {
                    aidl = true
                    buildConfig = true
                }

                packaging {
                    jniLibs {
                        useLegacyPackaging = true
                    }
                    resources.excludes.add("META-INF/notice.txt")
                    resources.excludes.add("META-INF/license.txt")
                    resources.excludes.add("META-INF/LICENSE")
                    resources.excludes.add("META-INF/NOTICE")
                    resources.excludes.add("META-INF/*.version")
                    resources.excludes.add("META-INF/versions/**")
                }

                dependenciesInfo {
                    includeInApk = false
                    includeInBundle = false
                }

                defaultConfig {
                    minSdk = if (isDevelop) {
                        libs.versionInt("appMinSDKDevelop")
                    } else {
                        libs.versionInt("appMinSDKNotDevelop")
                    }
                    targetSdk = libs.versionInt("appTargetSDK")
                    versionCode = libs.versionInt("appVersionCode")
                    versionName = libs.versionString("appVersionName")

                    buildConfigField("int", "TARGET_SDK", libs.versionString("appTargetSDK"))
                    buildConfigField("boolean", "FORCE_DEVELOPER_MODE", isDevelop.toString())

                    if (!isReleaseBuild) {
                        ndk {
                            abiFilters.clear()
                            //noinspection ChromeOsAbiSupport
                            abiFilters.addAll(
                                libs.versionString(
                                    if (isDevelop) "targetAbiDevelop" else "targetAbiNotDevelop"
                                ).split(",")
                            )
                        }
                    }
                    androidResources.localeFilters.clear()
                    androidResources.localeFilters.addAll(setOf("en", "ru"))
                }

                splits {
                    abi {
                        isEnable = isReleaseBuild
                        reset()
                        include("arm64-v8a", "armeabi-v7a", "x86_64")
                        isUniversalApk = false
                    }
                }

                lint {
                    abortOnError = true
                    checkReleaseBuilds = true
                }

                buildTypes {
                    release {
                        optimization {
                            enable = true
                        }
                    }
                    debug {
                        optimization {
                            enable = false
                        }
                    }
                }
            }

            configureKotlinJvm21(
                setOf(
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
}
