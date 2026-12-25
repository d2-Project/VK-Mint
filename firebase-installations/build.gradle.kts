plugins {
    id("vkmint.android.library")
}

fun String.commaString() = "\"${this}\""
fun Provider<String>.commaString() = "\"${this.get()}\""

android {
    namespace = "com.google.firebase.installations"

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions.add("type")
    productFlavors {
        create("vkmint") {
            dimension = "type"
            buildConfigField(
                "String",
                "PATCH_APP_ID",
                libs.versions.vkAppPackage.commaString()
            )
            buildConfigField(
                "String",
                "PATCH_APP_FINGERPRINT",
                libs.versions.vkAppFingerPrint.commaString()
            )
        }
        create("kate") {
            dimension = "type"
            buildConfigField(
                "String",
                "PATCH_APP_ID",
                libs.versions.kateAppPackage.commaString()
            )
            buildConfigField(
                "String",
                "PATCH_APP_FINGERPRINT",
                libs.versions.kateAppFingerPrint.commaString()
            )
        }
    }

    defaultConfig {
        buildConfigField("String", "VERSION_NAME_INSTALLATION", "19.1.2".commaString())
    }
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.jspecify)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.fragment)
    implementation(libs.firebase.common)
    implementation(libs.firebase.installations.interop)
    implementation(libs.firebase.components)
    implementation(libs.firebase.annotations)
    implementation(libs.gms.tasks)

    compileOnly(libs.auto.value.annotations)
    annotationProcessor(libs.auto.value)
}