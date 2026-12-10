plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.pondovenda"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.pondovenda"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Núcleo compartilhado Kotlin Multiplatform. A Activity Android continua sendo
    // o host do aplicativo e pode migrar cada integração de plataforma sem mudar
    // applicationId, dados locais ou comportamento já publicado.
    implementation(project(":shared"))
// noticicacoes
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // qr code bibliotecas
    implementation ("com.jakewharton.threetenabp:threetenabp:1.4.4")

    implementation ("com.google.mlkit:barcode-scanning:17.2.0")
    implementation ("com.google.mlkit:text-recognition:16.0.1")
    implementation ("androidx.camera:camera-camera2:1.3.0")
    implementation ("androidx.camera:camera-lifecycle:1.3.0")
    implementation ("androidx.camera:camera-view:1.3.0")
    // import PDF
    implementation ("com.itextpdf:itextg:5.5.10")

    //PushReflesh
    implementation("com.google.accompanist:accompanist-swiperefresh:0.31.5-beta")

// sharedPrefs
    implementation ("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")


    implementation(libs.androidx.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)


    // Compose BOM: gerencia automaticamente todas as versões das libs Compose
    implementation(platform("androidx.compose:compose-bom:2024.05.00"))
    implementation("androidx.compose.animation:animation:1.6.0")

    // Material3
    implementation("androidx.compose.material3:material3:1.3.0")

    // Outros Compose
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")

    // Icons
    implementation("androidx.compose.material:material-icons-extended")

    // Preserve existing JSON mappings for the Android domain models.
    implementation("com.google.code.gson:gson:2.10.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Testes (se necessário)
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.05.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
