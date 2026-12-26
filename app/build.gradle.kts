import java.util.Properties

// app modülünün build ayarları.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp) // Room'un kod üretimi için (kapt'tan daha hızlı)
}

// Google Maps API anahtarını koda gömmemek için local.properties dosyasından okuyoruz.
// local.properties içine şu satırı ekleyin:  MAPS_API_KEY=AIza....
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val mapsApiKey: String = localProps.getProperty("MAPS_API_KEY", "")

android {
    namespace = "com.ege.sehirrehberi"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ege.sehirrehberi"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Kütüphanelerin yalnızca kullandığımız dillerdeki metinleri pakete girsin
        resourceConfigurations += listOf("tr", "en")

        // AndroidManifest.xml içindeki ${MAPS_API_KEY} yer tutucusunu doldurur.
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    }

    buildTypes {
        release {
            // R8: kullanılmayan kodu ve kaynakları atar, kalanını hızlandırır (daha küçük ve hızlı uygulama)
            isMinifyEnabled = true
            isShrinkResources = true
            // Ayrı bir imza anahtarı gerekmeden telefonda denenebilsin; mağazaya yüklenecekse kendi anahtarınızı verin
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    // ViewBinding: findViewById yerine tip güvenli erişim sağlar.
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview) // ConcatAdapter için 1.2+ gerekir (Material 1.1 getiriyor)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.core.splashscreen)

    // MVVM: ViewModel + LiveData
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Ekranlar arası geçiş
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // Yerel veritabanı (çevrimdışı çalışma)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Harita ve GPS konum servisleri
    implementation(libs.play.services.maps)
    implementation(libs.play.services.location)

    // Fotoğraf yükleme / önbellekleme
    implementation(libs.glide)
}
