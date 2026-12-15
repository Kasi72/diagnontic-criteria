plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "org.psychiatryreference.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.psychiatryreference.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.4.1"
    }
    buildFeatures { compose = true }
    sourceSets.getByName("main").assets.srcDir(rootProject.file("private-content"))
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:design"))
    implementation(project(":core:reference"))
    implementation("androidx.activity:activity-compose:1.8.2")

}
