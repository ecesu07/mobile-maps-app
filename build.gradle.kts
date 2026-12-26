// Kök (root) build dosyası: Eklentiler burada tanımlanır, "apply false" ile sadece app modülünde uygulanır.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false
}
