import java.util.Properties

plugins {
    id("com.android.application")
}

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

fun localOrEnv(name: String): String =
    localProperties.getProperty(name) ?: System.getenv(name) ?: ""

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.ahmad.lirawidget"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ahmad.lirawidget"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.0.2"

        buildConfigField("String", "SPTODAY_API_KEY", localOrEnv("SPTODAY_API_KEY").asBuildConfigString())
        buildConfigField("String", "SPTODAY_BASE_URL", "\"https://api-v2.sp-today.com\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.collection:collection-jvm:1.5.0")
}

configurations.all {
    exclude(group = "androidx.collection", module = "collection")
    resolutionStrategy {
        force("androidx.collection:collection-jvm:1.5.0")
        eachDependency {
            if (requested.group == "androidx.lifecycle" && requested.version == "2.10.0") {
                useVersion("2.11.0")
            }
        }
    }
}
