plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "com.birdstudy.mitvspdif"
 compileSdk = 35
 defaultConfig { applicationId = "com.birdstudy.mitvspdif"; minSdk = 23; targetSdk = 28; versionCode = 2; versionName = "0.2" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.hierynomus:smbj:0.14.0") }
