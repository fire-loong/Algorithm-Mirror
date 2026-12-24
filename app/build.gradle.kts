plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.1.10"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.10"
}

val cloudBaseUrl = (project.findProperty("cloudBaseUrl") as String?) ?: "http://127.0.0.1:8000"
val cloudClientToken = (project.findProperty("cloudClientToken") as String?) ?: ""
val verificationSuffix = project.findProperty("verificationSuffix") as String?

android {
    namespace = "com.algorithmmirror"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.algorithmmirror"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("boolean", "LOCAL_TRIAL", "false")
        buildConfigField("String", "CLOUD_BASE_URL", "\"$cloudBaseUrl\"")
        // 低权限客户端令牌，与服务端 AM_CLIENT_TOKEN 对应；默认空串用于本机开发。
        buildConfigField("String", "CLOUD_CLIENT_TOKEN", "\"$cloudClientToken\"")
    }

    buildTypes {
        getByName("debug") {
            verificationSuffix?.let { applicationIdSuffix = it }
        }
        create("trial") {
            initWith(getByName("release"))
            applicationIdSuffix = ".trial" + verificationSuffix.orEmpty()
            versionNameSuffix = "-trial"
            signingConfig = signingConfigs.getByName("debug")
            vcsInfo.include = false
            buildConfigField("boolean", "LOCAL_TRIAL", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets.getByName("main").assets.srcDir(rootProject.file("shared"))

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    constraints {
        implementation("androidx.core:core-ktx:1.15.0") {
            because("Use the same AndroidX Core version for the app and the Android test classpath")
        }
    }
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    testImplementation("junit:junit:4.13.2")
}
