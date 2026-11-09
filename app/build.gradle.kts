import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Llave de subida a Google Play. Se busca primero en keystore.properties (raíz del proyecto,
// ignorado por git) y si no en ~/.dosana/keystore.properties, fuera de la carpeta sincronizada.
// Claves: storeFile, storePassword, keyAlias, keyPassword. Sin ese archivo el release sale sin firmar.
val signingProps =
    listOf(rootProject.file("keystore.properties"), File(System.getProperty("user.home"), ".dosana/keystore.properties"))
        .firstOrNull { it.isFile }
        ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

android {
    namespace = "com.dosana.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.dosana.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "2.1.0"
        // Solo la variante "share" (APK para pasar a otras personas fuera de Google Play) lo activa.
        buildConfigField("boolean", "UNLOCK_PRO", "false")
    }

    signingConfigs {
        if (signingProps != null) {
            create("upload") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("upload")?.let { signingConfig = it }
        }
        // APK para compartir a mano (sin Google Play no se puede comprar Pro): igual al release,
        // firmado con la misma llave y con Pro desbloqueado. ./gradlew assembleShare
        create("share") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "UNLOCK_PRO", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        disable += "AndroidGradlePluginVersion"
        disable += "GradleDependency"
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.materialkolor)
    implementation(libs.billing.ktx)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
