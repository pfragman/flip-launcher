plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.pfragman.fliplauncher"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.pfragman.fliplauncher"
        minSdk = 27
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "com.pfragman.fliplauncher.LauncherTestRunner"
    }

    signingConfigs {
        // The key and its password stay outside the repository: in ~/.gradle/gradle.properties on a Mac, and in
        // ORG_GRADLE_PROJECT_* variables on GitHub. See "Make a release" in the README.
        val keystore = providers.gradleProperty("flipLauncherKeystore").orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.gradleProperty("flipLauncherKeystorePassword").get()
                keyAlias = "release"
                // keytool's PKCS12 files have one password for the file and the key in it.
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Installs next to the real launcher, so tests and experiments can't wipe its settings.
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 cuts the dex from about 9 MB to under 1 MB, which on a 1 GB phone is RAM, not just APK size.
            isMinifyEnabled = true
            isShrinkResources = true
            // Without the release key, the debug key signs it, so anyone can still build and try a release. A phone
            // takes updates only from the same key, so the release workflow refuses an APK signed this way.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    // Each theme and built-in icon pack keeps its resources in a folder of its own.
    sourceSets.getByName("main") {
        res.directories += "src/main/themes/retro/res"
        res.directories += "src/main/iconpacks/retro/res"
    }
    buildFeatures {
        buildConfig = true
    }
    androidResources {
        // The launcher's own text is English only; drop the libraries' other translations.
        localeFilters += listOf("en")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    compileOnly(project(":framework-stubs"))
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.recyclerview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
