plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9.x 内置 Kotlin：不再需要 org.jetbrains.kotlin.android
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
