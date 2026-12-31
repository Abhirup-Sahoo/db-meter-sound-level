import java.util.Base64
import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Securely load release signing properties from local-only keystore.properties
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    FileInputStream(keystorePropertiesFile).use { stream ->
        keystoreProperties.load(stream)
    }
}

// Optional local-only properties from untracked local.properties (never committed to Git)
val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties()
if (localPropertiesFile.exists()) {
    FileInputStream(localPropertiesFile).use { stream ->
        localProperties.load(stream)
    }
}
fun sanitizeConfigValue(raw: String): String =
    raw.trim().takeIf { !it.contains("\"") && !it.contains("\\") }.orEmpty()

fun sanitizeSupabaseUrl(raw: String): String {
    val cleaned = sanitizeConfigValue(raw).trimEnd('/')
    return if (cleaned.startsWith("https://") && cleaned.length > "https://".length) cleaned else ""
}

fun sanitizeSupabaseAnonKey(raw: String): String {
    val cleaned = sanitizeConfigValue(raw)
    if (cleaned.isEmpty()) return ""
    if (cleaned.contains("service_role", ignoreCase = true)) return ""
    val jwtParts = cleaned.split('.')
    if (jwtParts.size >= 2) {
        val payloadContainsServiceRole = runCatching {
            val decoded = String(Base64.getUrlDecoder().decode(jwtParts[1]), Charsets.UTF_8)
            decoded.contains("service_role", ignoreCase = true)
        }.getOrDefault(false)
        if (payloadContainsServiceRole) return ""
    }
    return cleaned
}

val configuredTestDeviceIdsCsv = localProperties.getProperty("ADMOB_TEST_DEVICE_IDS", "")
    .split(',')
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.contains("\"") && !it.contains("\\") }
    .joinToString(",")
val releaseAdmobAppId = sanitizeConfigValue(
    localProperties.getProperty("ADMOB_APP_ID") ?: System.getenv("ADMOB_APP_ID") ?: ""
)
val releaseAdmobBannerId = sanitizeConfigValue(
    localProperties.getProperty("ADMOB_BANNER_AD_UNIT_ID") ?: System.getenv("ADMOB_BANNER_AD_UNIT_ID") ?: ""
)
val releaseAdmobNativeId = sanitizeConfigValue(
    localProperties.getProperty("ADMOB_NATIVE_AD_UNIT_ID") ?: System.getenv("ADMOB_NATIVE_AD_UNIT_ID") ?: ""
)
val hasReleaseAdmobConfig = releaseAdmobAppId.isNotEmpty() &&
    releaseAdmobBannerId.isNotEmpty() &&
    releaseAdmobNativeId.isNotEmpty()
val supabaseUrl = sanitizeSupabaseUrl(
    localProperties.getProperty("SUPABASE_URL") ?: System.getenv("SUPABASE_URL") ?: ""
)
val supabaseAnonKey = sanitizeSupabaseAnonKey(
    localProperties.getProperty("SUPABASE_ANON_KEY") ?: System.getenv("SUPABASE_ANON_KEY") ?: ""
)
val isSupabaseConfigured = supabaseUrl.startsWith("https://") && supabaseAnonKey.isNotBlank()

android {
    namespace = "com.ninemoonsmusic.dbmeter"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ninemoonsmusic.dbmeter"
        minSdk = 24
        targetSdk = 37
        versionCode = 52
        versionName = "1.5.0"

        val configuredReleaseChannel = (project.findProperty("releaseChannel") as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Release"
        require(configuredReleaseChannel == "Release" || configuredReleaseChannel == "Beta") {
            "Invalid -PreleaseChannel='$configuredReleaseChannel'. Expected 'Release' or 'Beta'."
        }
        buildConfigField("String", "RELEASE_CHANNEL", "\"$configuredReleaseChannel\"")
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
        buildConfigField("boolean", "IS_SUPABASE_CONFIGURED", isSupabaseConfigured.toString())
        buildConfigField(
            "String",
            "DEFAULT_UPDATE_METADATA_URL",
            "\"https://api.github.com/repos/Abhirup-Sahoo/db-meter-sound-level/releases\""
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                val storeFilePath = keystoreProperties.getProperty("storeFile", "release-keystore.jks")
                storeFile = rootProject.file(storeFilePath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            manifestPlaceholders["ADMOB_APP_ID"] =
                releaseAdmobAppId.ifEmpty { "ca-app-pub-0000000000000000~0000000000" }
            buildConfigField("boolean", "ENABLE_ADS", hasReleaseAdmobConfig.toString())
            buildConfigField("boolean", "ENABLE_TEST_ADS", "false")
            buildConfigField("boolean", "IS_TEST_AD_MODE", "false")
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$releaseAdmobBannerId\"")
            buildConfigField("String", "ADMOB_NATIVE_AD_UNIT_ID", "\"$releaseAdmobNativeId\"")
            buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"$configuredTestDeviceIdsCsv\"")
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
            buildConfigField("boolean", "ENABLE_ADS", "true")
            buildConfigField("boolean", "ENABLE_TEST_ADS", "true")
            buildConfigField("boolean", "IS_TEST_AD_MODE", "true")
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"ca-app-pub-3940256099942544/6300978111\"")
            buildConfigField("String", "ADMOB_NATIVE_AD_UNIT_ID", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"$configuredTestDeviceIdsCsv\"")
        }
        create("benchmark") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
            buildConfigField("boolean", "ENABLE_ADS", "false")
            buildConfigField("boolean", "ENABLE_TEST_ADS", "false")
            buildConfigField("boolean", "IS_TEST_AD_MODE", "false")
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"\"")
            buildConfigField("String", "ADMOB_NATIVE_AD_UNIT_ID", "\"\"")
            buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"\"")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("com.github.angelomarzocchi:compose-glass:2.4.0")
    implementation("com.google.guava:guava:33.7.2-android")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.maplibre.gl:android-sdk-opengl:13.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.register("runUnitTests") {
    group = "verification"
    description = "Runs the app's debug JVM unit tests."
    dependsOn("testDebugUnitTest")
}

