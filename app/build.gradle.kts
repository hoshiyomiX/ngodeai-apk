plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.ngodeai.apk"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.ngodeai.apk"
        minSdk = 24
        // targetSdk 28: exec() binary dari filesDir dilarang sejak API 29 (W^X)
        targetSdk = 28
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        create("release") {
            // Material signing disuntik CI via env (GitHub Secrets).
            // Tanpa env (build lokal tanpa setup) → tetap unsigned, tidak error.
            val ksPath = System.getenv("KEYSTORE_FILE")
            val ksPass = System.getenv("KEYSTORE_PASSWORD")
            val kAlias = System.getenv("KEY_ALIAS")
            val kPass = System.getenv("KEY_PASSWORD")
            if (ksPath != null && ksPass != null && kAlias != null && kPass != null) {
                storeFile = file(ksPath)
                storeType = "PKCS12"
                storePassword = ksPass
                keyAlias = kAlias
                keyPassword = kPass
            }
        }
    }

    buildTypes {
        release {
            // R8 shrink + obfuscate (kode app + library); resource shrinker ikut aktif.
            // Aset (assets/) tidak disentuh resource shrinker — runtime rootfs/binary aman.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
            // APK ini didistribusikan via sideload (GitHub Releases), bukan Play Store;
            // targetSdk 28 disengaja demi exec() proot dari filesDir (W^X, lihat README).
            lint {
                checkReleaseBuilds = false
                abortOnError = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    androidResources {
        // Aset runtime besar (rootfs .tar.gz) jangan dikompres ulang AAPT
        noCompress += "tar.gz"
    }

    sourceSets {
        getByName("main") {
            // -Pabi=<abi>  : APK per-ABI — srcDir menunjuk runtime-assets/runtime/<abi>
            // tanpa -Pabi  : APK universal — srcDir runtime-assets/runtime (semua ABI)
            // runtime-assets/ diisi scripts/prepare-assets.sh dan tidak dikomit.
            val abi = (project.findProperty("abi") as String?)?.trim().orEmpty()
            val runtimeDir = if (abi.isEmpty()) {
                rootProject.layout.projectDirectory.dir("runtime-assets/runtime")
            } else {
                rootProject.layout.projectDirectory.dir("runtime-assets/runtime/$abi")
            }
            assets.srcDir(runtimeDir)
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
