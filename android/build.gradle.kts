plugins {
    id("com.android.library")
}

group = "com.getbayun.purr"

android {
    namespace = "com.getbayun.purr"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        // Flutter chooses these versions.
        disable += listOf("AndroidGradlePluginVersion", "GradleDependency")
        // It wants a library from AndroidX for one call.
        disable += "UseKtx"
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation("androidx.annotation:annotation:1.9.1")
}
