import java.util.Properties

plugins {
    // AGP 9 ya incluye el soporte de Kotlin: no se aplica "org.jetbrains.kotlin.android".
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Firma de las releases: la clave nunca va en la repo. En local,
// keystore.properties (en .gitignore); en GitHub Actions, variables de entorno.
val keystore = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use { load(it) } } }

fun signingValue(key: String, env: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystore?.getProperty(key)

val storePath = signingValue("storeFile", "RISE_KEYSTORE")

android {
    namespace = "es.rise"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "es.rise"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"

        val contact = (project.findProperty("rise.contact") as String?).orEmpty().trim()
        buildConfigField("String", "CONTACT", "\"${contact.replace("\"", "")}\"")
        // La de pruebas: herramientas para preparar el regalo (no depende de si es depurable).
        buildConfigField("boolean", "PRUEBAS", "false")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    signingConfigs {
        if (storePath != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "RISE_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "RISE_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "RISE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // La de pruebas se instala al lado de la buena (nombre en src/debug/res).
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-pruebas"
            buildConfigField("boolean", "PRUEBAS", "true")
            // Optimizada como la buena: Compose en modo depurable va mucho más lento y así se
            // prueba lo que de verdad se nota en el móvil. Se firma con la clave de depuración.
            isDebuggable = false
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.kotlin_module",
                "/META-INF/androidx/**",
                "DebugProbesKt.bin",
            )
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

// Un esquema por versión de la base de datos, para poder comprobar las migraciones.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    // Instala los perfiles de arranque de Compose también fuera de Google Play (adb, APK).
    implementation(libs.androidx.profileinstaller)
    // Fecha de la foto (DateTimeOriginal) al guardarla en la galería.
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.datastore.preferences)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.glance.appwidget)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
