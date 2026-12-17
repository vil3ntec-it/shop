import java.security.KeyStore
import java.security.MessageDigest
plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.compose")
}

android {
  namespace = "ir.vil3ntec.tohid.admin"
  compileSdk = 35

  //  شماره‌ی نسخه از شماره‌ی ساخت CI می‌آید، مثل برنامه‌ی مشتری
  val versionBase = "1.0"
  val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 0

  defaultConfig {
    //  بسته‌ی جدا از برنامه‌ی مشتری: هر دو کنار هم روی یک گوشی نصب می‌شوند
    applicationId = "ir.vil3ntec.tohid.admin"
    minSdk = 24
    targetSdk = 35
    versionCode = 100 + buildNumber
    versionName = "$versionBase.$buildNumber"
    resourceConfigurations += listOf("fa", "en")
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
  }

  /*
   *  کلید امضا — همان کلید برنامه‌ی مشتری، از محیط.
   *
   *  بسته‌ی این برنامه جداست، پس یک کلید برای هر دو مشکلی ندارد و یک
   *  چیز کمتر برای گم کردن است.
   */
  fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

  // Unit tests and debug builds do not need distribution secrets. Packaging does.
  val keystorePath = env("TOHID_KEYSTORE")
  val keystorePass = env("TOHID_KEYSTORE_PASSWORD")
  val keystoreAlias = env("TOHID_KEY_ALIAS")
  val keystoreKeyPass = env("TOHID_KEY_PASSWORD") ?: keystorePass
  val retiredCertificate = "e6f4df44b118356e63064bb4029e5c81f6f6ce6a02b77889d60f8c2f5dc1fe5f"
  val signingFingerprint = if (keystorePath != null && keystorePass != null && keystoreAlias != null) {
    val keyStore = KeyStore.getInstance("JKS")
    file(keystorePath).inputStream().use { keyStore.load(it, keystorePass.toCharArray()) }
    require(keyStore.isKeyEntry(keystoreAlias)) { "Android signing alias is not a key entry" }
    MessageDigest.getInstance("SHA-256").digest(keyStore.getCertificate(keystoreAlias).encoded)
      .joinToString("") { "%02x".format(it) }.also {
        require(it != retiredCertificate) { "Retired Android signing certificate" }
      }
  } else ""

  val requireSigning = tasks.register("requireDistributionSigning") {
    doLast {
      require(signingFingerprint.isNotEmpty()) {
        "An external Android signing key, password and alias are required for packaging."
      }
    }
  }
  tasks.matching {
    it.name in setOf("validateSigningRelease", "validateSigningPreview", "packageRelease",
      "packagePreview", "signReleaseBundle", "signPreviewBundle", "bundleRelease", "bundlePreview")
  }.configureEach { dependsOn(requireSigning) }

  signingConfigs {
    create("release") {
      storeFile = keystorePath?.let { file(it) }
      storePassword = keystorePass
      keyAlias = keystoreAlias
      keyPassword = keystoreKeyPass
    }
  }

  buildTypes {
    release {
      signingConfig = signingConfigs.getByName("release")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  kotlinOptions { jvmTarget = "17" }
  buildFeatures { compose = true; buildConfig = true }
}

dependencies {
  val compose = platform("androidx.compose:compose-bom:2024.12.01")
  implementation(compose)
  implementation("androidx.core:core-ktx:1.15.0")
  implementation("androidx.activity:activity-compose:1.9.3")
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.ui:ui-graphics")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
  implementation("androidx.security:security-crypto:1.0.0")

  testImplementation("junit:junit:4.13.2")
}
