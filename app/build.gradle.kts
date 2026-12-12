import java.io.File
import java.security.SecureRandom
import java.time.ZonedDateTime
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

// ---------------------------------------------------------------------------------------
// App-lock verifier.
// The password is read from the APP_PASSWORD environment variable (GitHub Actions secret) or
// the -PappPassword Gradle property. Only a salted PBKDF2-HMAC-SHA256 verifier is written into
// BuildConfig; the clear-text password is never stored in the repository or in the APK.
// If no password is supplied the app asks the user to create one on first launch.
// ---------------------------------------------------------------------------------------
fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
  val mac = Mac.getInstance("HmacSHA256")
  mac.init(SecretKeySpec(password.toByteArray(Charsets.UTF_8), "HmacSHA256"))
  mac.update(salt)
  mac.update(byteArrayOf(0, 0, 0, 1))
  var u = mac.doFinal()
  val result = u.copyOf()
  for (i in 1 until iterations) {
    u = mac.doFinal(u)
    for (j in result.indices) result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
  }
  return result
}

val lockPassword: String = System.getenv("APP_PASSWORD") ?: (findProperty("appPassword") as String?) ?: ""
val lockIterations = 100_000
val lockSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
val lockHashHex = if (lockPassword.isEmpty()) "" else pbkdf2(lockPassword, lockSalt, lockIterations).toHexString()

// Optional release keystore (CI provides it from secrets). Without it the APK is signed with the
// default debug key so it is always installable.
// Trial period in months (default 2). Set TRIAL_MONTHS=0 for a build with no expiry.
val trialMonths: Long = System.getenv("TRIAL_MONTHS")?.toLongOrNull()
  ?: (findProperty("trialMonths") as String?)?.toLongOrNull()
  ?: 2L
val trialExpiresAt: Long =
  if (trialMonths <= 0L) 0L
  else ZonedDateTime.now().plusMonths(trialMonths).toInstant().toEpochMilli()

val releaseKeystoreFile: File? = System.getenv("KEYSTORE_PATH")
  ?.takeIf { it.isNotBlank() }
  ?.let { file(it) }
  ?.takeIf { it.exists() }

android {
  namespace = "com.alaqel.station"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.alaqel.station"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    buildConfigField("String", "LOCK_SALT", "\"${lockSalt.toHexString()}\"")
    buildConfigField("String", "LOCK_HASH", "\"$lockHashHex\"")
    buildConfigField("int", "LOCK_ITER", "$lockIterations")
    buildConfigField("long", "TRIAL_EXPIRES_AT", "${trialExpiresAt}L")
  }

  signingConfigs {
    if (releaseKeystoreFile != null) {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = System.getenv("STORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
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
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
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
}
