plugins {
    id("mihon.android.application")
    id("mihon.android.application.compose")
    kotlin("plugin.serialization")
}

android {
    namespace = "xyz.rayniyomi.plugin.lightnovel"

    defaultConfig {
        applicationId = "xyz.rayniyomi.plugin.lightnovel"
        versionCode = 2
        versionName = "0.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Local development signing config (optional).
    // CI uses r0adkll/sign-android-release action with PLUGIN_SIGNING_KEY secret.
    // For local signed builds, set these environment variables:
    //   PLUGIN_KEYSTORE_PATH=/path/to/keystore.jks
    //   PLUGIN_STORE_PASSWORD=<keystore password>
    //   PLUGIN_KEY_ALIAS=<key alias>
    //   PLUGIN_KEY_PASSWORD=<key password>
    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("PLUGIN_KEYSTORE_PATH") ?: "/dev/null")
            storePassword = System.getenv("PLUGIN_STORE_PASSWORD") ?: ""
            keyAlias = System.getenv("PLUGIN_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("PLUGIN_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            signingConfig = if (System.getenv("PLUGIN_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("release")
            } else {
                null
            }
        }
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(project(":lightnovel-contract"))

    implementation(androidx.appcompat)
    implementation(androidx.corektx)
    implementation(androidx.bundles.lifecycle)
    implementation(androidx.lifecycle.runtimecompose)

    implementation(platform(compose.bom))
    implementation(compose.activity)
    implementation(compose.foundation)
    implementation(compose.material3.core)
    implementation(compose.ui.tooling.preview)
    debugImplementation(compose.ui.tooling)
    debugImplementation(compose.ui.test.manifest)

    implementation(libs.jsoup)
    implementation(libs.material)
    implementation(kotlinx.serialization.json)
    implementation(kotlinx.coroutines.android)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.bundles.test)

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(platform(compose.bom))
    androidTestImplementation(compose.ui.test.junit4)
}
