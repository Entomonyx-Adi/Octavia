plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.adishura.octavia"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.adishura.octavia"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        // Tests only: -PapiBase=http://10.0.2.2:8080 points the app at a local fake GitHub.
        val apiBase = (project.findProperty("apiBase") as String?) ?: "https://api.github.com"
        buildConfigField("String", "API_BASE", "\"$apiBase\"")
        // "Sign in with GitHub" (device flow) needs the Client ID of Octavia's GitHub OAuth App.
        // It is public by design (no secret ships in the app). Without it, only token sign-in shows.
        val clientId = (project.findProperty("githubClientId") as String?) ?: System.getenv("OCTAVIA_CLIENT_ID") ?: ""
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$clientId\"")
        // Tests only: -PloginBase=http://10.0.2.2:8080 sends device sign-in to the fake GitHub too.
        val loginBase = (project.findProperty("loginBase") as String?) ?: "https://github.com"
        buildConfigField("String", "LOGIN_BASE", "\"$loginBase\"")
        manifestPlaceholders["cleartext"] = (apiBase.startsWith("http://") || loginBase.startsWith("http://")).toString()
        versionName = "RC XVI"
        // Release name shown in Settings → About. Change with each release.
        buildConfigField("String", "RELEASE_NAME", "\"Nautilus\"")
        // Only English is shown, so drop the other languages bundled by libraries.
        resourceConfigurations += "en"
    }

    // Release signing comes from GitHub Secrets (see README → For Developers).
    // Without them (local builds, forks, pull requests) the APK is signed with the
    // debug key so it still installs for testing, but it can't update the official app.
    val keystoreFile = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() && file(it).exists() }
    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 removes unused code: smaller APK, faster start. Rules in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            isDebuggable = false
            isCrunchPngs = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }

    packaging {
        // Build metadata the app never reads at runtime.
        resources.excludes += listOf("META-INF/*.version", "META-INF/**/*.kotlin_builtins", "kotlin/**", "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "META-INF/com.android.tools/**")
    }

    // The dependency list is for Google Play; Octavia is installed directly, so leave it out.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    // QR code for linking an authenticator app (pure Java, no Google services)
    implementation("com.google.zxing:core:3.5.3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
