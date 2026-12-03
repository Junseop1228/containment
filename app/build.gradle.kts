import com.android.build.api.variant.BuildConfigField

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
    alias(libs.plugins.maps.secrets)
}

secrets {
    propertiesFileName = "secrets.properties"
    defaultPropertiesFileName = "local.defaults.properties"
}

android {
    namespace = "com.example.containment"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.containment"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

androidComponents {
    onVariants { variant ->
        val mapsConfigured = variant.manifestPlaceholders.map { placeholders ->
            val key = placeholders["MAPS_API_KEY"].orEmpty().trim()
            key.isNotEmpty() && key != "DEFAULT_API_KEY" &&
                key != "YOUR_GOOGLE_MAPS_API_KEY" && key != "YOUR_API_KEY"
        }
        checkNotNull(variant.buildConfigFields).put(
            "MAPS_CONFIGURED",
            mapsConfigured.map { BuildConfigField("boolean", it.toString(), null) }
        )
        if (variant.buildType == "release") {
            val validateMapsKey = tasks.register("validate${variant.name.replaceFirstChar { it.uppercase() }}MapsKey") {
                inputs.property("mapsConfigured", mapsConfigured)
                doLast {
                    check(inputs.properties["mapsConfigured"] == true) {
                        "Set MAPS_API_KEY in the project root's secrets.properties before building release."
                    }
                }
            }
            tasks.matching { it.name == "pre${variant.name.replaceFirstChar { it.uppercase() }}Build" }
                .configureEach { dependsOn(validateMapsKey) }
        }
    }
}

dependencies {
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.id)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.location)
    implementation(libs.maps.compose)
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.commons.text)
    implementation(libs.vosk.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.lottie.anim)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.face.detection)
    implementation(libs.androidx.work.runtime.ktx)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.orgjson)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
