plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

version = "0.4.0-beta.2"
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-java-parameters", "-Xemit-jvm-type-annotations")
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()

}

// Standard keeps the MCP tool APIs and all three transports. No model prompts or token counting.
configurations.named("implementation") {
    exclude(group = "com.knuddels", module = "jtokkit")
    exclude(group = "org.springframework.ai", module = "spring-ai-template-st")
    exclude(group = "org.antlr", module = "antlr4-runtime")
}

dependencies {
    // Kotlin Standard Library
    implementation(libs.bundles.kotlin)
    implementation("org.apache.commons", "commons-compress", "1.27.1")
    implementation("com.mohamedrejeb.ksoup:ksoup-html:0.6.0")

    // Spring Boot
    implementation(libs.bundles.spring.boot)

    // JSON with Kotlin support
    implementation(libs.bundles.jackson)

    // Logging
    implementation(libs.bundles.logging)


    // Tests
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.bundles.junit)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.assertj.core)

    testImplementation("io.mockk:mockk:1.14.5")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:${libs.versions.springAi.get()}")
    }
}

val platformPath = providers.gradleProperty("PLATFORM_PATH")
tasks.test {
    useJUnitPlatform()
    maxHeapSize = "1536m"
    if (platformPath.isPresent) {
        systemProperty("platform.context.path", platformPath.get())
        outputs.upToDateWhen { false }
    } else {
        listOf("TypeNameResolutionTest", "PlatformContextReaderTest", "HbkReaderTest",
            "McpServerIntegrationTest").forEach { exclude("**/$it.class") }
    }
}

tasks.jar { enabled = false }
tasks.bootJar {
    mainClass.set("ru.alkoleft.context.McpServerApplicationKt")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    from(listOf("LICENSE", "NOTICE.md", "SOURCES.md", "THIRD-PARTY-NOTICES.md", "DEPENDENCIES.md")) { into("META-INF") }
    from("licenses") { into("META-INF/licenses") }
}
tasks.processResources {
    inputs.property("serverVersion", project.version)
    filesMatching("application.yml") {
        filter { it.replace("@serverVersion@", project.version.toString()) }
    }
}
