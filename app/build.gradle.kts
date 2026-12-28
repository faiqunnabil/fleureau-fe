import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystoreFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystoreFile.exists()) keystoreFile.inputStream().use(::load)
    }

val serverProperties =
    Properties().apply {
        val file = rootProject.file("server.properties")
        if (file.exists()) file.inputStream().use(::load)
    }
val serverUrl: String = serverProperties.getProperty("url", "")

android {
    namespace = "io.github.faiqunnabil.fleureau"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }

    defaultConfig {
        applicationId = "io.github.faiqunnabil.fleureau"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "0.17.0"
        buildConfigField("String", "SERVER_URL", "\"$serverUrl\"")
        listOf("project", "app", "key", "sender").forEach {
            val value = serverProperties.getProperty("firebase.$it", "")
            buildConfigField("String", "FIREBASE_${it.uppercase()}", "\"$value\"")
        }
        manifestPlaceholders["cleartext"] = serverUrl.startsWith("http://")
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    lint {
        warningsAsErrors = true
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencyLocking {
    lockAllConfigurations()
}

// Lint and KSP still resolve releases of these with known vulnerabilities.
configurations.configureEach {
    resolutionStrategy.force(
        "com.google.guava:guava:33.8.0-jre",
        "org.apache.commons:commons-lang3:3.22.0",
        "org.apache.httpcomponents:httpclient:4.5.14",
        "org.bouncycastle:bcpkix-jdk18on:1.87",
        "org.bouncycastle:bcprov-jdk18on:1.87",
        "org.bouncycastle:bcutil-jdk18on:1.87"
    )
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.glance.appwidget)
    implementation(libs.work.runtime)
    implementation(libs.room.runtime)
    implementation(libs.coroutines.android)
    implementation(libs.firebase.messaging)
    ksp(libs.room.compiler)

    constraints {
        implementation(libs.fragment) { because("Firebase brings 1.1.0, which breaks activity results") }
    }

    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.test.core)
}
