import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class VkmintAndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            val libs = libsCatalog()
            extensions.configure<LibraryExtension> {
                configureCommonAndroid(this)
                defaultConfig {
                    minSdk = if (libs.isDevelopBuild()) {
                        libs.versionInt("appMinSDKDevelop")
                    } else {
                        libs.versionInt("appMinSDKNotDevelop")
                    }
                }
            }
            configureKotlinJvm21()
        }
    }
}
