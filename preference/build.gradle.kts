plugins {
    id("vkmint.android.library")
}

android {
    namespace = "de.maxr1998.modernpreferences"
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlin.parcelize.runtime)
    compileOnly(libs.kotlin.annotations)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.collection)
    implementation(libs.androidx.coordinatorlayout)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(project(":recyclerview"))
    implementation(libs.androidx.constraintlayout)
    implementation(project(":material"))
}