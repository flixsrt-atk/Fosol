import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.firebase.crashlytics)
}

val configuredLegalBaseUrl = "https://healthycropping.app"
val configuredLegalDraft = true
val configuredLegalWebLinkEnabled = false

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.applet.ogpivl"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    buildConfigField("String", "LEGAL_BASE_URL", "\"$configuredLegalBaseUrl\"")
    buildConfigField("String", "PRIVACY_POLICY_URL", "\"$configuredLegalBaseUrl/privacy-policy.html\"")
    buildConfigField("String", "TERMS_OF_USE_URL", "\"$configuredLegalBaseUrl/terms.html\"")
    buildConfigField("String", "ACCOUNT_DELETION_URL", "\"$configuredLegalBaseUrl/account-deletion.html\"")
    buildConfigField("boolean", "LEGAL_DRAFT", configuredLegalDraft.toString())
    buildConfigField("boolean", "LEGAL_WEB_LINK_ENABLED", configuredLegalWebLinkEnabled.toString())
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
    create("benchmark") {
      initWith(getByName("release"))
      signingConfig = signingConfigs.getByName("debugConfig")
      matchingFallbacks += listOf("release")
      isDebuggable = false
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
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
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        val preloadedM2 = file("/home/appuser/.m2/repository")
        if (preloadedM2.exists() && System.getProperty("maven.repo.local").isNullOrBlank()) {
          it.systemProperty("maven.repo.local", preloadedM2.absolutePath)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  bundle {
    language {
      enableSplit = true
    }
    density {
      enableSplit = true
    }
    abi {
      enableSplit = true
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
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
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.analytics)
  implementation(libs.firebase.config)
  implementation(libs.firebase.crashlytics)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  // implementation(libs.play.services.maps)
  // implementation(libs.maps.compose)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.palette.ktx)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.play.app.update)
  implementation(libs.play.app.update.ktx)
  implementation(libs.litert)
  implementation(libs.mlkit.image.labeling)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.work.testing)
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

abstract class VerifyReleaseLegalReadinessTask : org.gradle.api.DefaultTask() {
  @get:org.gradle.api.tasks.Input
  abstract val legalDraft: org.gradle.api.provider.Property<Boolean>

  @get:org.gradle.api.tasks.Input
  abstract val legalBaseUrl: org.gradle.api.provider.Property<String>

  @get:org.gradle.api.tasks.InputFiles
  abstract val legalFiles: org.gradle.api.file.ConfigurableFileCollection

  @org.gradle.api.tasks.TaskAction
  fun verify() {
    val issues = mutableListOf<String>()
    if (legalDraft.get()) {
      issues += "LEGAL_DRAFT is still true in app/build.gradle.kts."
    }
    val baseUrl = legalBaseUrl.get()
    if (baseUrl.contains("healthycropping.app", ignoreCase = true) || !baseUrl.startsWith("https://")) {
      issues += "legalBaseUrl is still a placeholder or non-HTTPS URL: '$baseUrl'."
    }
    legalFiles.files.sortedBy { it.path }.forEach { f ->
      if (!f.exists()) {
        issues += "Required legal file is missing: ${f.path}"
      } else if (f.readText().contains("INSERT_", ignoreCase = true)) {
        issues += "Unfilled 'INSERT_' token found in ${f.name}"
      }
    }
    if (issues.isNotEmpty()) {
      throw org.gradle.api.GradleException(
        "Release build blocked — legal readiness check failed:\n - " + issues.joinToString("\n - ")
      )
    }
  }
}

val verifyReleaseLegalReadiness = tasks.register<VerifyReleaseLegalReadinessTask>("verifyReleaseLegalReadiness") {
  group = "verification"
  description = "Fails release builds/bundles while LEGAL_DRAFT is true, INSERT_ tokens remain, or legalBaseUrl is healthycropping.app."
  legalDraft.set(configuredLegalDraft)
  legalBaseUrl.set(configuredLegalBaseUrl)
  legalFiles.from(
    file("src/main/assets/legal_privacy.json"),
    file("src/main/assets/legal_terms.json"),
    rootProject.file("index.html"),
    rootProject.file("privacy-policy.html"),
    rootProject.file("terms.html"),
    rootProject.file("account-deletion.html")
  )
}

tasks.matching { it.name == "preReleaseBuild" || it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
  dependsOn(verifyReleaseLegalReadiness)
}

