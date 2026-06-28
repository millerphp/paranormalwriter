plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}

// Aggregate coverage gate across modules that enforce 100% (grows per milestone).
tasks.register("jacocoCoverageVerification") {
    group = "verification"
    description = "Runs coverage verification across modules that enforce gates."
    dependsOn(":core:domain:jacocoTestCoverageVerification")        // M0
    dependsOn(":tools:strokebank-gen:jacocoTestCoverageVerification") // M1
    dependsOn(":data:strokebank:jacocoTestCoverageVerification")    // M1
    dependsOn(":core:composition:jacocoTestCoverageVerification")   // M2
    dependsOn(":data:presets:jacocoTestCoverageVerification")       // M2
    dependsOn(":core:selection:jacocoTestCoverageVerification")     // M3
    dependsOn(":feature:signals:jacocoTestCoverageVerification")    // M4
    dependsOn(":feature:capture:jacocoTestCoverageVerification")    // M5
    dependsOn(":feature:session:jacocoTestCoverageVerification")    // M6
    dependsOn(":data:persistence:jacocoTestCoverageVerification")   // M7
    dependsOn(":feature:review:jacocoTestCoverageVerification")     // M8
    dependsOn(":feature:hardening:jacocoTestCoverageVerification")  // M9
}
