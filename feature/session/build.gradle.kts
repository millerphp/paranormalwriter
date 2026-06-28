// Session orchestration + foreground service (ADR 007). Ported from
// ../ParanormalVoice at M6: the Word-Selector→TTS leg is replaced by the Writer
// pipeline (Signal Snapshot → Selection.selectStroke → accumulate Drawing →
// DrawingBoundary lull → CaptureWriter). Foreground-service plumbing ports verbatim.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    jacoco
}

android {
    namespace = "com.paranormalwriter.feature.session"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        debug { enableUnitTestCoverage = true }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:selection"))
    implementation(project(":core:composition"))
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// --- JaCoCo for Android unit tests (100% INSTRUCTION gate, ADR/PLAN) ---
private val buildDirFile = layout.buildDirectory.get().asFile
private val coverageExclusions = listOf(
    "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
    // Thin Android foreground-service adapters: exercised by the on-device
    // instrumented test, but Robolectric's classloader bypasses the JaCoCo agent
    // so they earn no coverage credit. ALL their real logic lives in the pure
    // SessionCoordinator + SessionRecovery, which ARE gated to 100%.
    "**/SessionService*",
    "**/SessionServiceController*",
)

private fun JacocoReportBase.wireCoverageInputs() {
    classDirectories.setFrom(
        fileTree("$buildDirFile/tmp/kotlin-classes/debug") { exclude(coverageExclusions) }
    )
    sourceDirectories.setFrom(files("src/main/kotlin", "src/main/java"))
    // Exact exec path (not a broad build-dir scan) so the task declares no
    // implicit dependency on androidTest resource outputs.
    executionData.setFrom(
        file("$buildDirFile/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
    )
}

tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    wireCoverageInputs()
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.register<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn("jacocoTestReport")
    wireCoverageInputs()
    violationRules {
        rule {
            limit {
                counter = "INSTRUCTION"
                minimum = "1.00".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn("jacocoTestCoverageVerification")
}
