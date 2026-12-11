import java.io.File
import java.security.KeyStore

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val walletVersionName: String =
    (project.findProperty("walletVersionName") as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0"
val walletVersionCode: Int =
    (project.findProperty("walletVersionCode") as? String)?.toIntOrNull() ?: 10000

val homeDir: String = System.getProperty("user.home") ?: ""
val keystorePath: String = System.getenv("WALLET_KEYSTORE")
    ?: "$homeDir/.local/share/wallet-signing/wallet-release.p12"
val keystoreFile = File(keystorePath)
val keystorePassword: String = System.getenv("WALLET_KEYSTORE_PASS")
    ?: System.getenv("WALLET_KEYSTORE_PASSWORD")
    ?: run {
        val passPath = System.getenv("WALLET_KEYSTORE_PASS_FILE")
            ?: "$homeDir/.local/share/wallet-signing/wallet-release.pass"
        val passFile = File(passPath)
        if (passFile.isFile) passFile.readText().trim() else ""
    }

fun resolvePkcs12Alias(file: File, pass: String): String? {
    val explicit = System.getenv("WALLET_KEY_ALIAS")?.takeIf { it.isNotBlank() }
    if (explicit != null) return explicit
    return runCatching {
        val ks = KeyStore.getInstance("PKCS12")
        file.inputStream().use { ks.load(it, pass.toCharArray()) }
        val aliases = ks.aliases()
        if (aliases.hasMoreElements()) aliases.nextElement() else null
    }.getOrNull()
}

val releaseKeyAlias: String? =
    if (keystoreFile.isFile && keystorePassword.isNotEmpty()) {
        resolvePkcs12Alias(keystoreFile, keystorePassword)
    } else {
        null
    }

android {
    namespace = "com.shakilnwz.wallet"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.shakilnwz.wallet"
        minSdk = 26
        targetSdk = 35
        versionCode = walletVersionCode
        versionName = walletVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreFile.isFile && keystorePassword.isNotEmpty() && releaseKeyAlias != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = keystorePassword
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.androidx.biometric)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
}
