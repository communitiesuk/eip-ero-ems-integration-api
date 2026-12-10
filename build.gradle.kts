import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jlleitschuh.gradle.ktlint.tasks.KtLintCheckTask
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask
import org.owasp.dependencycheck.reporting.ReportGenerator.Format.HTML
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage
import java.lang.ProcessBuilder.Redirect

plugins {
    id("org.springframework.boot") version "4.1.3"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("jvm") version "2.5.0"
    kotlin("kapt") version "2.5.0"
    kotlin("plugin.spring") version "2.5.0"
    kotlin("plugin.jpa") version "2.5.0"
    kotlin("plugin.allopen") version "2.5.0"
    id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
    id("org.openapi.generator") version "7.28.0"
    id("org.owasp.dependencycheck") version "13.0.0"
    id("org.liquibase.gradle") version "3.1.1"
}

buildscript {
    dependencies {
        classpath("org.liquibase:liquibase-core:5.0.4")
    }
}

group = "uk.gov.dluhc"
version = "latest"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

extra["awsSdkVersion"] = "2.54.17"
extra["springCloudAwsVersion"] = "4.1.0"
extra["junitJupiterVersion"] = "6.0.3"
// EROPSPT-801: Pinned versions which resolve vulnerabilities - these should be reviewed when upgrading springboot.
extra["tomcat.version"] = "11.0.29"
extra["logback.version"] = "1.6.5"
extra["hibernate.version"] = "7.4.17.Final"

allOpen {
    annotations("jakarta.persistence.Entity", "jakarta.persistence.MappedSuperclass", "jakarta.persistence.Embedabble")
}

val awsProfile = System.getenv("AWS_PROFILE_ARG") ?: "--profile code-artifact"
val codeArtifactToken =
    "aws codeartifact get-authorization-token --domain erop-artifacts --domain-owner 063998039290 --query authorizationToken --output text $awsProfile"
        .runCommand()

repositories {
    mavenCentral()
    maven {
        url = uri("https://erop-artifacts-063998039290.d.codeartifact.eu-west-2.amazonaws.com/maven/api-repo/")
        credentials {
            username = "aws"
            password = codeArtifactToken
        }
    }
}

liquibase {
    activities.register("main")
    runList = "main"
}

dependencies {
    // framework
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("tools.jackson.core:jackson-databind")
    implementation("io.github.oshai:kotlin-logging-jvm:8.0.7")
    implementation("org.apache.commons:commons-lang3")
    implementation("org.mapstruct:mapstruct:1.6.3")
    kapt("org.mapstruct:mapstruct-processor:1.6.3")

    // internal libs
    implementation("uk.gov.dluhc:logging-library:4.7.0")
    implementation("uk.gov.dluhc:messaging-support-library:3.9.0")
    implementation("uk.gov.dluhc:email-client:1.6.0")

    // api
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("io.swagger.core.v3:swagger-annotations:3.0.0")
    implementation("org.springframework:spring-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-restclient")

    // spring security
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    // jpa/liquibase
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-liquibase")
    implementation("org.apache.commons:commons-text:1.15.0")
    implementation("org.hibernate.orm:hibernate-envers")

    // mysql
    runtimeOnly("com.mysql:mysql-connector-j")
    // AWS Advanced JDBC Wrapper (replaces the unsupported aws-mysql-jdbc). Requires software.amazon.awssdk:rds for IAM auth.
    runtimeOnly("software.amazon.jdbc:aws-advanced-jdbc-wrapper:4.7.0")
    // TODO EROPSPT-802: aws-mysql-jdbc is deprecated and only kept until the infra config has switched to
    // software.amazon.jdbc.Driver / jdbc:aws-wrapper:mysql:// in all environments. Remove it afterwards
    runtimeOnly("software.aws.rds:aws-mysql-jdbc:1.1.15")
    runtimeOnly("software.amazon.awssdk:rds")

    // AWS dependencies (that are defined in the BOM "software.amazon.awssdk")
    implementation("software.amazon.awssdk:sts")
    // email
    implementation("software.amazon.awssdk:ses")

    // messaging
    implementation("org.springframework:spring-messaging")
    implementation(platform("io.awspring.cloud:spring-cloud-aws-dependencies:${property("springCloudAwsVersion")}"))
    implementation("io.awspring.cloud:spring-cloud-aws-starter")
    implementation("io.awspring.cloud:spring-cloud-aws-starter-sqs")

    implementation("io.github.acm19:aws-request-signing-apache-interceptor:4.0.1")
    implementation("org.apache.httpcomponents.client5:httpclient5")

    // caching
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation("com.github.ben-manes.caffeine:caffeine")

    // Scheduling
    implementation("net.javacrumbs.shedlock:shedlock-spring:7.11.0")
    implementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:7.11.0")

    // tests
    testImplementation("software.amazon.awssdk:sqs") // required to send messages to a queue, which we only need to do in test at the moment
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.mockito.kotlin:mockito-kotlin:6.4.0")
    testImplementation("net.datafaker:datafaker:2.7.0")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
    testImplementation("org.springframework.boot:spring-boot-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-webtestclient")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter:2.0.5")
    testImplementation("org.testcontainers:testcontainers:2.0.5")
    testImplementation("org.testcontainers:testcontainers-mysql:2.0.5")
    testImplementation("org.awaitility:awaitility-kotlin:4.3.0")

    testImplementation("org.wiremock.integrations:wiremock-spring-boot-standalone:4.4.3")
    testImplementation("net.datafaker:datafaker:2.7.0")

    // AWS library to support tests
    testImplementation("software.amazon.awssdk:auth")
    // Libraries to support creating JWTs in tests
    testImplementation("io.jsonwebtoken:jjwt-impl:0.13.0")
    testImplementation("io.jsonwebtoken:jjwt-jackson:0.13.0")
    // EROPSPT-733: Jackson v2 packages used by jjwt, should be reviewed if upgrading jjwt-jackson
    testImplementation("com.fasterxml.jackson.core:jackson-databind:2.23.0")
    testImplementation("com.fasterxml.jackson.core:jackson-core:2.23.0")

    // Logging
    runtimeOnly("net.logstash.logback:logstash-logback-encoder:9.0")
    // Liquibase plugin for local development
    val liquibaseRuntime by configurations
    liquibaseRuntime("org.liquibase:liquibase-core")
    liquibaseRuntime("com.mysql:mysql-connector-j")
    liquibaseRuntime("org.springframework.boot:spring-boot")
    liquibaseRuntime("info.picocli:picocli:4.7.7")
    liquibaseRuntime("javax.xml.bind:jaxb-api:2.3.1")
}

dependencyManagement {
    imports {
        mavenBom("io.awspring.cloud:spring-cloud-aws-dependencies:${property("springCloudAwsVersion")}")
        mavenBom("software.amazon.awssdk:bom:${property("awsSdkVersion")}")
        mavenBom("org.junit:junit-bom:${property("junitJupiterVersion")}")
    }
}

@OptIn(ExperimentalKotlinGradlePluginApi::class)
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
        jvmTarget.set(JvmTarget.JVM_17)
    }

    // Kotlin 2.5.0 enables the unused return value checker by default, we disable this for tests.
    returnValueCheckerModeForTests = ReturnValueCheckerMode.Disabled
}

tasks.withType<KotlinCompile> {
    dependsOn(tasks.withType<GenerateTask>())
}

tasks.withType<Test> {
    dependsOn(tasks.withType<GenerateTask>())
    useJUnitPlatform()
    jvmArgs("--add-opens", "java.base/java.time=ALL-UNNAMED")
}

tasks.withType<GenerateTask> {
    enabled = false
    validateSpec.set(true)
    outputDir.set("$projectDir/build/generated")
    generatorName.set("kotlin-spring")
    generateModelTests.set(false)
    generateModelDocumentation.set(false)
    globalProperties.set(
        mapOf(
            "apis" to "false",
            "invokers" to "false",
            "models" to "",
        ),
    )
    configOptions.set(
        mapOf(
            "dateLibrary" to "java8",
            "serializationLibrary" to "jackson",
            "enumPropertyNaming" to "UPPERCASE",
            "useBeanValidation" to "true",
            "useSpringBoot3" to "true",
        ),
    )
}

// Register Checker API generations

tasks.register("api-generate RegisterCheckApi model", GenerateTask::class) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/registerchecker/RegisterCheckerAPIs.yaml")
    packageName.set("uk.gov.dluhc.registercheckerapi")
    configOptions.put("documentationProvider", "none")
}

tasks.register("api-generate IERApi model", GenerateTask::class) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/external/ier/reference/IER-EROP-APIs.yaml")
    packageName.set("uk.gov.dluhc.external.ier")
}

tasks.register("api-generate rca-sqs-messaging model", GenerateTask::class) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/registerchecker/sqs/RegisterSqsMessaging.yaml")
    packageName.set("uk.gov.dluhc.registercheckerapi.messaging")
}

// EMS integration API generations

tasks.register("generate-models-from-openapi-document-EMSIntegrationAPIs.yaml", GenerateTask::class) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/ems/EMSIntegrationAPIs.yaml")
    packageName.set("uk.gov.dluhc.emsintegrationapi")
}
// Postal SQS Message
tasks.register(
    "generate-models-from-openapi-document-postal-vote-application-sqs-messaging.yaml",
    GenerateTask::class,
) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/ems/sqs/postal-vote-application-sqs-messaging.yaml")
    packageName.set("uk.gov.dluhc.emsintegrationapi.messaging")
}

tasks.register(
    "generate-models-from-openapi-document-proxy-vote-application-sqs-messaging.yaml",
    GenerateTask::class,
) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/ems/sqs/proxy-vote-application-sqs-messaging.yaml")
    packageName.set("uk.gov.dluhc.emsintegrationapi.messaging")
}

// TODO remove this once differences have been reconciled with RC version of dependency
tasks.register("api-generate IERApi model for EMS", GenerateTask::class) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/ems/external/ier/reference/IER-EROP-APIs.yaml")
    packageName.set("uk.gov.dluhc.external.ier.ems")
}

tasks.register(
    "generate-models-from-remove-application-ems-integration-data-sqs-messaging.yaml",
    GenerateTask::class,
) {
    enabled = true
    inputSpec.set("$projectDir/src/main/resources/openapi/ems/sqs/remove-application-ems-integration-data-sqs-messaging.yaml")
    packageName.set("uk.gov.dluhc.emsintegrationapi.messaging")
}

// Add the generated code to the source sets
sourceSets["main"].java {
    this.srcDir("$projectDir/build/generated")
}

// Linting is dependent on GenerateTask
tasks.withType<KtLintCheckTask> {
    dependsOn(tasks.withType<GenerateTask>())
}

tasks.withType<BootBuildImage> {
    builder.set("paketobuildpacks/builder-jammy-base")
    environment.set(
        mapOf(
            "BP_HEALTH_CHECKER_ENABLED" to "true",
            // Netty 4.2 defaults to the adaptive allocator; pin to the pooled allocator
            "BPE_DELIM_JAVA_TOOL_OPTIONS" to " ",
            "BPE_APPEND_JAVA_TOOL_OPTIONS" to "-Dio.netty.allocator.type=pooled",
        )
    )
    buildpacks.set(
        listOf(
            "docker.io/paketobuildpacks/amazon-corretto:9.8.4",
            "urn:cnb:builder:paketo-buildpacks/java",
            "docker.io/paketobuildpacks/health-checker",
        )
    )
}

// Exclude generated code from linting
ktlint {
    filter {
        exclude {
            projectDir
                .toURI()
                .relativize(it.file.toURI())
                .path
                .contains("/generated/")
        }
    }
}
// ktlint 1.8.0 runs on the Kotlin 2.2.21 compiler which is incompatible with our project's Kotlin version.
// TODO: EROPSPT-786 Migrate to ktfmt and detekt
configurations.matching { it.name.startsWith("ktlint") }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion("2.2.21")
        }
    }
}

kapt {
    arguments {
        arg("mapstruct.defaultComponentModel", "spring")
        arg("mapstruct.unmappedTargetPolicy", "IGNORE")
    }
    correctErrorTypes = true
}

fun String.runCommand(): String {
    val parts = this.split("\\s".toRegex())
    val process =
        ProcessBuilder(*parts.toTypedArray())
            .redirectOutput(Redirect.PIPE)
            .start()
    process.waitFor()
    return process.inputStream
        .bufferedReader()
        .readText()
        .trim()
}

// Configuration for the OWASP dependency check
dependencyCheck {
    autoUpdate = true
    failOnError = true
    failBuildOnCVSS = 0.toFloat()
    analyzers.assemblyEnabled = false
    analyzers.centralEnabled = true
    format = HTML.name
    suppressionFiles = listOf("owasp.suppressions.xml")
}
