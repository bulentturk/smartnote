import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Sürüm imzası: parolalar secrets.properties (repoya girmez), anahtar depo dışında durur.
// Depo yolu SMARTNOTE_STORE_FILE ile verilemezse ~/.smartnote/release.jks kullanılır.
val signingPropertiesFile = rootProject.file("secrets.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.exists()) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}
val releaseStoreFile = File(
    signingProperties.getProperty("SMARTNOTE_STORE_FILE")
        ?: File(System.getProperty("user.home"), ".smartnote/release.jks").absolutePath
)
val hasReleaseSigning = releaseStoreFile.exists() &&
    !signingProperties.getProperty("SMARTNOTE_STORE_PASSWORD").isNullOrBlank()

android {
    namespace = "com.bulent.smartnote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bulent.smartnote"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseStoreFile
                storePassword = signingProperties.getProperty("SMARTNOTE_STORE_PASSWORD")
                keyAlias = signingProperties.getProperty("SMARTNOTE_KEY_ALIAS", "smartnote")
                keyPassword = signingProperties.getProperty("SMARTNOTE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:database"))
    implementation(project(":document"))
    implementation(project(":ink"))
    implementation(project(":recognition"))
    implementation(project(":search"))
    implementation(project(":pdf"))
    implementation(project(":backup"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
