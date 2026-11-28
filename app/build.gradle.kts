import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.junit5)
    jacoco
}

// ---------- Firma del APK release ----------
// Los datos de la firma están en keystore.properties (raíz del proyecto) y el .jks en keystore/.
val propiedadesFirma = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

android {
    namespace = "cl.lacasajojo.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.lacasajojo.app"
        // minSdk 26: permite java.time, java.util.Base64, PBKDF2WithHmacSHA256 y canales de notificación sin parches.
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // URL del gateway de los microservicios. 10.0.2.2 = "localhost" del PC visto desde el emulador.
        // Celular físico: http://IP-DE-TU-PC:8080/ (y agregar esa IP en res/xml/network_security_config.xml).
        buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/\"")
    }

    signingConfigs {
        create("release") {
            if (propiedadesFirma.isNotEmpty()) {
                storeFile = rootProject.file(propiedadesFirma.getProperty("storeFile"))
                storePassword = propiedadesFirma.getProperty("storePassword")
                keyAlias = propiedadesFirma.getProperty("keyAlias")
                keyPassword = propiedadesFirma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Room exporta el esquema de la base de datos (útil para escribir migraciones en versiones futuras).
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// ---------- Cobertura de código (JaCoCo): solo la capa viewmodel ----------
jacoco { toolVersion = "0.8.12" }

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    classDirectories.setFrom(
        fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
            include("cl/lacasajojo/app/viewmodel/**")
            exclude("**/ViewModelFactories*")
        }
    )
    sourceDirectories.setFrom("src/main/java")
    executionData.setFrom(
        fileTree(layout.buildDirectory) { include("jacoco/testDebugUnitTest.exec") }
    )
}

dependencies {
    // Red: microservicios propios (Retrofit + Gson + log de peticiones)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)

    // AndroidX base
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    // Jetpack Compose + Material Design 3 (versiones controladas por el BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    // Navegación
    implementation(libs.androidx.navigation.compose)

    // Persistencia local: Room sobre SQLite (procesador KSP)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Corrutinas y Flow
    implementation(libs.kotlinx.coroutines.android)

    // Pruebas unitarias (JVM): ./gradlew test
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit.jupiter)            // JUnit 5: @Test, Assertions, extensiones
    testRuntimeOnly(libs.junit.vintage)               // mantiene vivos los 7 tests viejos de JUnit 4
    testRuntimeOnly(libs.junit.platform.launcher)     // motor que ejecuta JUnit 5 en Gradle
    testImplementation(libs.mockk)                    // repositorios falsos
    testImplementation(libs.turbine)                  // probar Flow / canales de mensajes

    // Pruebas instrumentadas (requieren emulador o teléfono): ./gradlew connectedDebugAndroidTest
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.kotlinx.coroutines.test)


}
