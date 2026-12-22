import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    application
    id("org.springframework.boot") version "4.2.1"
}

group = "com.aws.carddemo"
version = "1.0.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    // `installDist` produces bin/carddemo-batch, the file-to-file batch CLI.
    applicationName = "carddemo-batch"
    mainClass = "com.aws.carddemo.batch.BatchCli"
}

springBoot {
    mainClass = "com.aws.carddemo.CardDemoApplication"
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:all,-serial,-processing")
}

tasks.test {
    useJUnitPlatform {
        excludeTags("db")
    }
    maxHeapSize = "512m"
}

tasks.register<Test>("dbTest") {
    description = "Runs tests that need PostgreSQL (CARDDEMO_DB_URL)."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform { includeTags("db") }
}
