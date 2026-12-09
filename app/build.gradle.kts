plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

fun localProperty(key: String): String {
    val file = rootProject.file("local.properties")
    if (!file.exists()) return ""
    file.readLines().forEach { line ->
        val trimmed = line.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) return@forEach
        val idx = trimmed.indexOf('=')
        if (trimmed.substring(0, idx).trim() == key) {
            return trimmed.substring(idx + 1).trim()
                .removeSurrounding("\"")
                .removeSurrounding("'")
        }
    }
    return ""
}

/** Read a key from gitignored keystore.properties (same style as local.properties). */
fun keystoreProperty(key: String): String {
    val file = rootProject.file("keystore.properties")
    if (!file.exists()) return ""
    file.readLines().forEach { line ->
        val trimmed = line.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) return@forEach
        val idx = trimmed.indexOf('=')
        if (trimmed.substring(0, idx).trim() == key) {
            return trimmed.substring(idx + 1).trim()
                .removeSurrounding("\"")
                .removeSurrounding("'")
        }
    }
    return ""
}

/** Env var first, then keystore.properties. Never commit secrets. */
fun signingValue(envKey: String, propsKey: String): String {
    val fromEnv = System.getenv(envKey)?.trim().orEmpty()
    if (fromEnv.isNotEmpty()) return fromEnv
    return keystoreProperty(propsKey)
}

val releaseStoreFilePath = signingValue("TAPBOOK_STORE_FILE", "storeFile")
val releaseStorePassword = signingValue("TAPBOOK_STORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("TAPBOOK_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("TAPBOOK_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning =
    releaseStoreFilePath.isNotBlank() &&
        releaseStorePassword.isNotBlank() &&
        releaseKeyAlias.isNotBlank() &&
        releaseKeyPassword.isNotBlank() &&
        file(releaseStoreFilePath).isFile

android {
    namespace = "com.tapbook.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.tapbook.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        vectorDrawables.useSupportLibrary = true
        val supabaseUrl = localProperty("SUPABASE_URL").replace("\\", "\\\\").replace("\"", "\\\"")
        val supabaseKey = localProperty("SUPABASE_ANON_KEY").replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseKey\"")
        val updateUrl = localProperty("UPDATE_MANIFEST_URL").replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateUrl\"")
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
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
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "Release signing not configured. Set TAPBOOK_STORE_FILE / " +
                        "TAPBOOK_STORE_PASSWORD / TAPBOOK_KEY_ALIAS / TAPBOOK_KEY_PASSWORD " +
                        "or create keystore.properties from keystore.properties.example."
                )
            }
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.security:security-crypto:1.0.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
}
