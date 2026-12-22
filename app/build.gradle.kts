plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace="com.birdstudy.mitvspdif"; compileSdk=35
 defaultConfig { applicationId="com.birdstudy.mitvspdif"; minSdk=23; targetSdk=28; versionCode=3; versionName="0.3" }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
}
dependencies { implementation("eu.agno3.jcifs:jcifs-ng:2.1.10") }
