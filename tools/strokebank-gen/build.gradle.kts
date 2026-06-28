// Build-time CLI (ADR 015): enumerate abstract stroke families → packed Stroke
// Bank asset, shared format via :core:domain's StrokeBankCodec.
plugins {
    alias(libs.plugins.kotlin.jvm)
    jacoco
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.3")
}

// The Main runner is a dev entry point (file I/O); exclude it from the coverage
// gate. The deterministic enumeration in StrokeFamilies is gated at 100%.
val coverageExclusions = listOf("**/MainKt.class")

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.named("jacocoTestReport"))
}

tasks.named<JacocoReport>("jacocoTestReport") {
    dependsOn(tasks.test)
    classDirectories.setFrom(
        files(classDirectories.files.map { fileTree(it) { exclude(coverageExclusions) } })
    )
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn(tasks.test)
    classDirectories.setFrom(
        files(classDirectories.files.map { fileTree(it) { exclude(coverageExclusions) } })
    )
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
    dependsOn(tasks.named("jacocoTestCoverageVerification"))
}

// Regenerates the committed Stroke Bank asset (ADR 015). Deterministic.
// Run: ./gradlew :tools:strokebank-gen:generateStrokeBank
tasks.register<JavaExec>("generateStrokeBank") {
    group = "build"
    description = "Enumerates the abstract stroke families into data/strokebank's packed asset."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.paranormalwriter.tools.strokebank.MainKt")
    val out = "${rootProject.projectDir}/data/strokebank/src/main/assets/strokebank/strokes.bin"
    args(out)
}
