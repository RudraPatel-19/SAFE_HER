import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.safeher.vxqrmk"
    minSdk = 24
    targetSdk = 36
    versionCode = providers.gradleProperty("safeher.versionCode").orNull?.toIntOrNull() ?: 1
    versionName = providers.gradleProperty("safeher.versionName").orNull?.ifBlank { null } ?: "1.0.0"

    val dotEnvFile = rootProject.file(".env")
    val dotEnvCartoKey = if (dotEnvFile.exists()) {
      dotEnvFile.readLines()
        .firstOrNull { it.trim().startsWith("CARTO_API_KEY=") }
        ?.substringAfter("=")
        ?.trim()
        ?.trim('"')
    } else null
    val resolvedCartoKey = (dotEnvCartoKey?.takeIf { it.isNotEmpty() }
      ?: providers.environmentVariable("CARTO_API_KEY").orNull?.trim()?.trim('"')
      ?: "")
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
    buildConfigField("String", "CARTO_API_KEY", "\"$resolvedCartoKey\"")

    val dotEnvMapsKey = if (dotEnvFile.exists()) {
      dotEnvFile.readLines()
        .firstOrNull { it.trim().startsWith("MAPS_API_KEY=") }
        ?.substringAfter("=")
        ?.trim()
        ?.trim('"')
    } else null
    val resolvedMapsKey = (dotEnvMapsKey?.takeIf { it.isNotEmpty() }
      ?: providers.environmentVariable("MAPS_API_KEY").orNull?.trim()?.trim('"')
      ?: "")
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
    buildConfigField("String", "MAPS_API_KEY", "\"$resolvedMapsKey\"")
    manifestPlaceholders["MAPS_API_KEY"] = resolvedMapsKey

    fun resolveDotEnvOrEnv(keyName: String): String {
      val fromFile = if (dotEnvFile.exists()) {
        dotEnvFile.readLines()
          .firstOrNull { it.trim().startsWith("$keyName=") }
          ?.substringAfter("=")
          ?.trim()
          ?.trim('"')
      } else null
      return (fromFile?.takeIf { it.isNotEmpty() }
        ?: providers.environmentVariable(keyName).orNull?.trim()?.trim('"')
        ?: "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
    }

    val resolvedSupabaseUrl = resolveDotEnvOrEnv("SUPABASE_URL")
    val resolvedSupabasePublishableKey = resolveDotEnvOrEnv("SUPABASE_PUBLISHABLE_KEY")
    buildConfigField("String", "SUPABASE_URL", "\"$resolvedSupabaseUrl\"")
    buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$resolvedSupabasePublishableKey\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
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
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all { testTask ->
        val cachedSdkDir = file("/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7")
        if (cachedSdkDir.exists()) {
          testTask.systemProperty("robolectric.offline", "true")
          testTask.systemProperty("robolectric.dependency.dir", cachedSdkDir.absolutePath)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("CARTO_API_KEY")
  ignoreList.add("MAPS_API_KEY")
  ignoreList.add("SUPABASE_URL")
  ignoreList.add("SUPABASE_PUBLISHABLE_KEY")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(project(":shared"))
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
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
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(libs.firebase.ai)
  // Firebase Firestore and Firebase Storage removed — SafeHer uses Supabase PostgreSQL & Storage
  // authenticated with Firebase Auth third-party JWTs.
  // implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.messaging)
  // implementation(libs.firebase.storage)
  implementation(platform(libs.supabase.bom))
  implementation(libs.supabase.postgrest)
  implementation(libs.supabase.storage)
  implementation(libs.ktor.client.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.firebase.appcheck.recaptcha)
  debugImplementation(libs.firebase.appcheck.debug)
  implementation(libs.androidx.biometric)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.play.services.location)
  implementation(libs.play.services.maps)
  implementation(libs.maps.compose)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
