import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release signing material is never committed. Provide it through keystore.properties
// (git-ignored) or the matching environment variables, which CI supplies from secrets.
//
// Values are read literally. `java.util.Properties.load` is deliberately NOT used: it decodes
// bytes as ISO-8859-1 and treats `\\` as an escape, so a password with a backslash or an accent
// becomes a different value, and a Windows path such as C:\\keys\\upload.jks fails outright with
// "Malformed \\uxxxx encoding". Problems with special characters: prefer the environment
// variables, which pass values through untouched.
fun readSigningProperties(file: File): Map<String, String> {
    if (!file.exists()) return emptyMap()
    return file.readLines(Charsets.UTF_8)
        .filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
        .mapNotNull { line ->
            // Split on the first '=' only, so passwords may contain '='.
            val separator = line.indexOf('=')
            if (separator <= 0) null else line.take(separator).trim() to line.substring(separator + 1)
        }
        .toMap()
}

val keystoreProperties = readSigningProperties(rootProject.file("keystore.properties"))

fun signingValue(property: String, env: String): String? =
    keystoreProperties[property]?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable(env).orNull?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "KERB_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "KERB_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "KERB_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "KERB_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it != null }

android {
    namespace = "com.zukydeveloper.kerbshield"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.zukydeveloper.kerbshield"
        minSdk = 26
        targetSdk = 37
        // CI supplies explicit values for every release. Defaults keep local development builds reproducible.
        versionCode = providers.gradleProperty("appVersionCode").map { value -> value.toInt() }.getOrElse(1)
        versionName = providers.gradleProperty("appVersionName").getOrElse("1.0")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            // Without secrets this stays unsigned so local builds and CI keep working; the
            // publishable artifacts are produced wherever the signing secrets are available.
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        // Keep Java and Kotlin bytecode targets aligned with the toolchain below.
        // AGP 9 derives the Kotlin JVM target from compileOptions, so a mismatch here would
        // silently make jvmToolchain(17) misleading rather than set the Kotlin target.
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        lintConfig = file("lint.xml")
    }
    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
