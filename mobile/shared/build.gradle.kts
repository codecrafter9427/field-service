plugins {
    kotlin("multiplatform")
    id("com.android.library")
}

kotlin {
    androidTarget {
        compilations.all {
            kotlinOptions {
                jvmTarget = "17"
            }
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Shared logic stubs only — networking libs added when API client is implemented
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {}
        iosMain.dependencies {}
    }
}

android {
    namespace = "com.businessai.fieldservice.shared"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// Avoid brittle network fetch of lint-gradle during local/CI assemble when
// corporate TLS interception breaks Google Maven (annotations still unused).
tasks.matching {
    it.name.startsWith("extract") && it.name.endsWith("Annotations") ||
        it.name.contains("lintVital", ignoreCase = true) ||
        it.name.contains("lintAnalyze", ignoreCase = true)
}.configureEach {
    enabled = false
}
