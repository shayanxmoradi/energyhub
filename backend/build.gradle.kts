plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.spring.boot)
}

group = "dev.energyhub"

kotlin {
    jvmToolchain(25)
    compilerOptions {
        allWarningsAsErrors = true
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

// Hibernate needs a no-arg constructor and non-final entities; Kotlin classes are final by default.
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.Embeddable")
    annotation("jakarta.persistence.MappedSuperclass")
}

dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(platform(libs.spring.modulith.bom))

    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.springdoc.openapi.webmvc.api)
    implementation(libs.kotlin.reflect)
    implementation(libs.jackson.module.kotlin)
    runtimeOnly(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.modulith.starter.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.bootJar {
    archiveFileName = "energyhub-backend.jar"
}

tasks.test {
    useJUnitPlatform()
}

// Deliberately invalid module layouts used by ModuleBoundariesTest. They get their own source
// set because Spring Modulith ignores classes compiled from a source set named `test`.
val architectureFixtures: SourceSet by sourceSets.creating

dependencies {
    testRuntimeOnly(architectureFixtures.output)
}

// Tests that need Docker live in their own source set so `test` stays fast and
// Docker-free. `check` runs both.
val integrationTestSources: SourceSet =
    sourceSets.create("integrationTest") {
        compileClasspath += sourceSets.main.get().output
        runtimeClasspath += sourceSets.main.get().output
    }

configurations[integrationTestSources.implementationConfigurationName]
    .extendsFrom(configurations.testImplementation.get())
configurations[integrationTestSources.runtimeOnlyConfigurationName]
    .extendsFrom(configurations.testRuntimeOnly.get())

dependencies {
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestImplementation"(libs.testcontainers.junit.jupiter)
}

// The database image is defined once, in compose.yaml, and reused by Testcontainers
// so local development and tests cannot drift apart.
val postgresImage: Provider<String> =
    providers.fileContents(rootProject.layout.projectDirectory.file("compose.yaml")).asText.map { compose ->
        val image = Regex("""^\s*image:\s*(postgres:\S+)\s*$""", RegexOption.MULTILINE).find(compose)
        checkNotNull(image) { "compose.yaml must declare a postgres image" }.groupValues[1]
    }

val integrationTest by tasks.registering(Test::class) {
    description = "Runs integration tests against PostgreSQL in Testcontainers (requires Docker)."
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    testClassesDirs = integrationTestSources.output.classesDirs
    classpath = integrationTestSources.runtimeClasspath
    shouldRunAfter(tasks.test)
    useJUnitPlatform()
    systemProperty("energyhub.postgres.image", postgresImage.get())
}

tasks.check {
    dependsOn(integrationTest)
}
