plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.nat.hub"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.an29.ruai"
        minSdk = 30
        targetSdk = 34
        versionCode = 3
        versionName = "0.2.1-alpha"
    }

    val ruaiStore = providers.gradleProperty("RUAI_STORE_FILE").orNull
    signingConfigs {
        if (ruaiStore != null) create("ruai") {
            storeFile = file(ruaiStore)
            storePassword = providers.gradleProperty("RUAI_STORE_PASSWORD").get()
            keyAlias = "ruai"
            keyPassword = providers.gradleProperty("RUAI_STORE_PASSWORD").get()
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // kunci rilis bila ada di ~/.gradle/gradle.properties, kalau tidak: debug key (jangan dibagikan)
            signingConfig = signingConfigs.getByName(if (ruaiStore != null) "ruai" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.graphics:graphics-shapes:1.1.0")
}
