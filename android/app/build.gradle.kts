import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

// app version follows the game: versionName "184", versionCode 184*10 + build (see Version.kt)
val gameVersion = (findProperty("gameVersion") as String?)?.toInt() ?: 184
val buildNo = (findProperty("buildNo") as String?)?.toInt() ?: 0

// release signing: android/keystore.properties (never committed) names the upload key and its passwords
val ksFile = rootProject.file("keystore.properties")
val ks = Properties().apply { if (ksFile.exists()) ksFile.inputStream().use { load(it) } }

android {
  signingConfigs {
    if (ksFile.exists()) create("release") {
      storeFile = file(ks.getProperty("storeFile")); storePassword = ks.getProperty("storePassword")
      keyAlias = ks.getProperty("keyAlias"); keyPassword = ks.getProperty("keyPassword")
    }
  }
  buildTypes {
    getByName("release") {
      signingConfig = signingConfigs.findByName("release")
      isMinifyEnabled = false
    }
  }
  namespace = "io.github.thechickenmarengo.drift"
  compileSdk = 36
  defaultConfig {
    applicationId = "io.github.thechickenmarengo.drift"
    minSdk = 26
    targetSdk = 36
    versionCode = gameVersion * 10 + buildNo
    versionName = gameVersion.toString()
    buildConfigField("int", "GAME_VERSION", gameVersion.toString())
    buildConfigField("int", "BUILD_NO", buildNo.toString())
  }
  buildFeatures { buildConfig = true }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  androidResources { noCompress += "html" }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
  implementation("androidx.webkit:webkit:1.18.0")
  implementation("androidx.core:core-ktx:1.17.0")
  implementation("androidx.activity:activity-ktx:1.12.4")
  implementation("androidx.media:media:1.7.1")
  testImplementation("junit:junit:4.13.2")
}
