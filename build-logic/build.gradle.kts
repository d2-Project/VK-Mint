plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly("com.android.tools.build:gradle:${libs.versions.agpVersion.get()}")
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlinVersion.get()}")
}

gradlePlugin {
    plugins {
        register("vkmintAndroidLibrary") {
            id = "vkmint.android.library"
            implementationClass = "VkmintAndroidLibraryConventionPlugin"
        }
        register("vkmintAndroidApplication") {
            id = "vkmint.android.application"
            implementationClass = "VkmintAndroidApplicationConventionPlugin"
        }
    }
}
