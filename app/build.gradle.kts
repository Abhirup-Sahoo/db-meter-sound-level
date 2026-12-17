import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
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

android {
    namespace = "com.ninemoonsmusic.dbmeter"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ninemoonsmusic.dbmeter"
        minSdk = 24
        targetSdk = 37
        versionCode = 21
        versionName = "1.4.9"

        buildConfigField("String", "RELEASE_CHANNEL", "\"Release\"")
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

    kotlinOptions {
        jvmTarget = "17"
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
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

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
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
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

tasks.register<JavaExec>("runUnitTests") {
    dependsOn("compileDebugUnitTestKotlin", "compileDebugKotlin")
    mainClass.set("org.junit.runner.JUnitCore")
    args(
        "com.ninemoonsmusic.dbmeter.AudioProcessingEngineTest",
        "com.ninemoonsmusic.dbmeter.AlertDetectorTest",
        "com.ninemoonsmusic.dbmeter.SoundHistoryRepositoryTest",
        "com.ninemoonsmusic.dbmeter.SavedSessionSerializationTest",
        "com.ninemoonsmusic.dbmeter.AppUpdateInfoTest",
        "com.ninemoonsmusic.dbmeter.VersionTrackingTest",
        "com.ninemoonsmusic.dbmeter.GlassRenderingTest",
        "com.ninemoonsmusic.dbmeter.SecurityAndUpdateServiceTest",
        "com.ninemoonsmusic.dbmeter.UpdaterHardeningTest",
        "com.ninemoonsmusic.dbmeter.NoiseAnalyticsCalculatorTest",
        "com.ninemoonsmusic.dbmeter.FrequencyAnalyzerTest",
        "com.ninemoonsmusic.dbmeter.WeightingFilterTest",
        "com.ninemoonsmusic.dbmeter.CsvAndPdfExportTest",
        "com.ninemoonsmusic.dbmeter.WidgetStateAndMigrationTest",
        "com.ninemoonsmusic.dbmeter.AdMobPolicyTest",
        "com.ninemoonsmusic.dbmeter.StartupIntroTest",
        "com.ninemoonsmusic.dbmeter.SoundNewsTest",
        "com.ninemoonsmusic.dbmeter.GlobalSoundNewsNotificationTest",
        "com.ninemoonsmusic.dbmeter.OpticDesignAndInteractionsTest",
        "com.ninemoonsmusic.dbmeter.NativeLiquidGlassTest"
    )
    classpath = files(
        project.configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
            attributes {
                attribute(org.gradle.api.attributes.Attribute.of("artifactType", String::class.java), "android-classes-jar")
            }
        }.files,
        android.bootClasspath,
        project.layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes"),
        project.layout.buildDirectory.dir("tmp/kotlin-classes/debug"),
        project.layout.buildDirectory.dir("tmp/kotlin-classes/debugUnitTest")
    )
}

tasks.withType<Test>().configureEach {
    dependsOn("runUnitTests")
    // Due to Windows non-ASCII en-dash in directory path, Gradle test worker argfiles fail with ClassNotFoundException
    // We delegate unit test execution to runUnitTests which executes cleanly via JavaExec
    enabled = false
}

