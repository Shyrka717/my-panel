plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun secret(name: String): String =
    providers.environmentVariable(name).orNull
        ?: providers.gradleProperty(name).orNull
        ?: ""

val keystorePath = secret("OBHOD_KEYSTORE")

android {
    namespace = "app.obhod"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "app.obhod"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "CERT_SHA256", "\"${secret("OBHOD_CERT_SHA256").uppercase()}\"")
        buildConfigField("String", "LICENSE_PUBKEY", "\"${secret("OBHOD_LICENSE_PUBKEY")}\"")

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
        externalNativeBuild {
            ndkBuild {
                targets += "hev-socks5-tunnel"
                arguments += listOf(
                    "APP_PLATFORM=android-26",
                    "APP_CFLAGS+=-DPKGNAME=app/obhod/core -DCLSNAME=TProxyService -ffile-prefix-map=${rootDir}=.",
                    "APP_LDFLAGS+=-Wl,--build-id=none",
                )
            }
        }
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    signingConfigs {
        if (keystorePath.isNotEmpty()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = secret("OBHOD_KEYSTORE_PASSWORD")
                keyAlias = secret("OBHOD_KEY_ALIAS")
                keyPassword = secret("OBHOD_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystorePath.isNotEmpty()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/kotlin/**", "DebugProbesKt.bin")
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// With built-in Kotlin, kotlin.compilerOptions.jvmTarget defaults to
// android.compileOptions.targetCompatibility (17), so no kotlin{} block needed.

dependencies {
    // Pinned to the last Compose generation that compiles against API 36.
    // Compose UI/foundation 1.12+ and lifecycle 2.11+ require compileSdk 37,
    // whose platform is not yet in the stable SDK channel on CI runners.
    val compose = "1.11.4"
    implementation("androidx.compose.ui:ui:$compose")
    implementation("androidx.compose.foundation:foundation:$compose")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
