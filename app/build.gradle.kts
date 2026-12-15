import com.android.build.api.variant.impl.VariantOutputImpl

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.thunder.lockstyles"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.thunder.lockstyles"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        // The LG V60 is arm64 only; this keeps ONNX Runtime's native libraries (and the APK) small.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // IS-Net model (assets/depth/isnet.onnx) is read straight from the APK, so it must stay uncompressed.
    androidResources {
        noCompress += "onnx"
    }

    // debug-signed like Thunder Styles, so every build is installable; re-sign with the ROM platform key for /system_ext/priv-app
    val releaseSigning = signingConfigs.getByName("debug")

    buildTypes {
        debug {
            signingConfig = releaseSigning
        }
        release {
            optimization {
                enable = true
                keepRules {
                    files.add(file("proguard-rules.pro"))
                }
            }
            signingConfig = releaseSigning
        }
        create("dev") {
            initWith(getByName("release"))
            optimization {
                enable = true
            }
            signingConfig = releaseSigning
            matchingFallbacks += listOf("release")
        }
        create("review") {
            initWith(getByName("release"))
            optimization {
                enable = true
            }
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    lint {
        checkReleaseBuilds = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output is VariantOutputImpl) {
                output.outputFileName = "Thunder Lock Styles ${android.defaultConfig.versionName}.apk"
            }
        }
    }
}

tasks.register("printVersionName") {
    val versionName = android.defaultConfig.versionName
    doLast {
        println(versionName)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.lyricon.subscriber)
    implementation(libs.smartspacer.sdk.client)
    implementation(libs.superlyric.api)
    implementation(libs.kyant.backdrop)
    implementation(libs.kyant.shapes)
        implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.health.connect)
    implementation(libs.onnxruntime.android)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
