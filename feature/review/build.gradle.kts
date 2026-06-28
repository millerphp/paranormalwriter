// Review: gallery of Drawings + Stroke-Log replay, Marks, export (F-005). Ported
// from ../ParanormalVoice at M8 (audio player → Drawing gallery + Stroke-Log replay).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    jacoco
}

android {
    namespace = "com.paranormalwriter.feature.review"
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
    implementation(project(":core:composition"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)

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

// --- JaCoCo for Android unit tests (100% INSTRUCTION gate on pure logic, PLAN M8) ---
private val buildDirFile = layout.buildDirectory.get().asFile
private val coverageExclusions = listOf(
    "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
    // Thin FileProvider/share-sheet adapter (F-005): pure Android framework glue
    // (file I/O, URI grants, ACTION_SEND_MULTIPLE chooser). ALL naming/MIME/format
    // DECISIONS live in the gated ExportArtifacts / SessionExporter, gated to 100%.
    "**/SessionShareLauncher*",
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
