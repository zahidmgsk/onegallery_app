import java.util.Base64

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
}

// Extract local debug keystore if missing to assure flawless signing across all build layers
val keystoreFile = file("${rootDir}/debug.keystore")
val base64File = file("${rootDir}/debug.keystore.base64")
if (!keystoreFile.exists() && base64File.exists()) {
    try {
        val b64String = base64File.readText().trim().replace("\\s".toRegex(), "")
        val decodedBytes = Base64.getDecoder().decode(b64String)
        keystoreFile.writeBytes(decodedBytes)
        println("SUCCESS: Re-extracted debug.keystore from workspace base64 template.")
    } catch (e: Exception) {
        println("WARNING: Could not automatically restore debug.keystore: ${e.message}")
        e.printStackTrace()
    }
}

android {
  namespace = "com.example"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.aistudio.oneplusgallery.kgpqzt"
    minSdk = 23
    targetSdk = 35
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}

tasks.register("copyApkToWorkspaceRoot") {
    dependsOn("packageDebug")
    val buildApkFile = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk")
    
    // Resolve to standard Java File objects in the configuration phase so they are serializable and point to the actual project root
    val src = buildApkFile.get().asFile
    val destRoot = File(project.rootDir, "app-debug.apk")
    val destBuildOut = File(project.rootDir, ".build-outputs/app-debug.apk")
    val fallbackSource = File(project.rootDir, ".build-outputs/app-debug.apk")
    
    inputs.file(buildApkFile)
    outputs.files(destRoot, destBuildOut)
    
    doLast {
        if (src.exists()) {
            src.copyTo(destRoot, overwrite = true)
            src.copyTo(destBuildOut, overwrite = true)
            println("SUCCESS: Fresh targetSdk 35 build output copied to both root and .build-outputs!")
            println("Original APK details: Path: ${src.absolutePath}, Size: ${src.length()} bytes (${src.length() / 1024 / 1024.0} MB)")
            println("Workspace root APK details: Path: ${destRoot.absolutePath}, Size: ${destRoot.length()} bytes (${destRoot.length() / 1024 / 1024.0} MB)")
        } else {
            println("Warning: Fresh build output app-debug.apk not found at ${src.absolutePath}")
            if (fallbackSource.exists()) {
                fallbackSource.copyTo(destRoot, overwrite = true)
                println("Fallback copy: copied source .build-outputs/app-debug.apk to app-debug.apk")
                println("Fallback APK details: Size: ${destRoot.length()} bytes")
            }
        }
    }
}


