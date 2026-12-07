import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText.orNull?.reader()?.use { load(it) }
}
val railKitApiUrl = localProperties.getProperty("railkit.api", "").trim()
val railKitToken = localProperties.getProperty("railkit.token", "").trim()
require(railKitToken.isEmpty() || (railKitApiUrl.isNotEmpty() && railKitToken.matches(Regex("[A-Za-z0-9._~-]+")))) {
    "railkit.token requires railkit.api and a valid bearer token."
}
val pnrBackendUrl = localProperties.getProperty("railexpert.backend", "").trim()
val githubRepoUrl = localProperties.getProperty("github.repo.URL", "").trim().trimEnd('/').removeSuffix(".git")

if (githubRepoUrl.isNotEmpty()) {
    val uri = runCatching { URI(githubRepoUrl) }.getOrNull()
    require(uri != null && uri.scheme == "https" && uri.host.equals("github.com", ignoreCase = true) &&
        uri.port == -1 && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
        Regex("/[A-Za-z0-9-]+/[A-Za-z0-9_.-]+").matches(uri.rawPath) &&
        uri.rawPath.substringAfterLast('/') !in listOf(".", "..")) {
        "github.repo.URL must be an HTTPS GitHub repository URL."
    }
}

if (railKitApiUrl.isNotEmpty()) {
    val uri = runCatching { URI(railKitApiUrl) }.getOrNull()
    require(
        uri != null && uri.scheme.equals("https", ignoreCase = true) &&
            uri.host != null && uri.rawUserInfo == null &&
            uri.rawQuery == null && uri.rawFragment == null &&
            uri.rawPath in listOf("", "/")
    ) { "railkit.api must be an HTTPS origin." }
}

if (pnrBackendUrl.isNotEmpty()) {
    val uri = runCatching { URI(pnrBackendUrl) }.getOrNull()
    require(uri != null && uri.host != null && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && uri.rawPath in listOf("", "/") &&
        (uri.scheme == "https" || (uri.scheme == "http" && uri.host in listOf("10.0.2.2", "127.0.0.1")))
    ) { "railexpert.backend must be an HTTPS origin or an Android debug loopback origin." }
}

android {
    namespace = "com.re.railexpert"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.re.railexpert"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "RAILKIT_API_URL", "\"$railKitApiUrl\"")
        buildConfigField("String", "PNR_BACKEND_URL", "\"$pnrBackendUrl\"")
        buildConfigField("String", "GITHUB_REPO_URL", "\"$githubRepoUrl\"")
    }

    buildTypes {
        debug {
            buildConfigField("String", "RAILKIT_TOKEN", "\"$railKitToken\"")
        }
        release {
            buildConfigField("String", "RAILKIT_TOKEN", "\"\"")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
