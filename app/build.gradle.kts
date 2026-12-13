plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.mathieu.madtrainer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mathieu.madtrainer"
        minSdk = 26
        targetSdk = 35
        // Numéro incrémenté automatiquement par GitHub Actions (permet les mises à jour par-dessus)
        val build = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = build
        versionName = "1.0.$build"
    }

    signingConfigs {
        // Clé fixe versionnée : chaque APK peut s'installer par-dessus le précédent sans perdre les données.
        // Projet perso : à remplacer par des secrets GitHub si le dépôt devient public.
        create("mad") {
            storeFile = file("release.jks")
            storePassword = "madtrainer"
            keyAlias = "mad"
            keyPassword = "madtrainer"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("mad")
        }
        debug {
            signingConfig = signingConfigs.getByName("mad")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Health Connect (1.1.0 stable exige compileSdk 36 / AGP 8.9)
    implementation("androidx.health.connect:connect-client:1.1.0-beta01")
    // Contrôle de la musique (Spotify…) : MediaControllerCompat (aléatoire, lecture d'une URI)
    implementation("androidx.media:media:1.7.0")
    // Fond de carte OpenStreetMap pour le parcours (sans clé d'API)
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    // Rappels d'hydratation en arrière-plan
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // Scan des codes-barres (scanner Google Play services : pas de permission caméra ni de modèle embarqué)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    testImplementation("junit:junit:4.13.2")
}
