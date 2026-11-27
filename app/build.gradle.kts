plugins {
    id("com.android.application")
}

android {
    namespace = "com.touchless.studio.packagetrackerbb244c"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.touchless.studio.packagetrackerbb244c"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "1.0"
        testInstrumentationRunner = "com.touchless.studio.packagetrackerbb244c.test.StudioTestRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })
    androidTestImplementation("junit:junit:4.13.2")
}
