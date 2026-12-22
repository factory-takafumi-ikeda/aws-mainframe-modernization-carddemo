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
    runtimeOnly("org.postgresql:postgresql")

    testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    // `installDist` produces bin/carddemo-batch, the file-to-file batch CLI.
    applicationName = "carddemo-batch"
    mainClass = "com.aws.carddemo.batch.BatchCli"
}

// `installDist` also produces bin/carddemo-online, the file-to-file runner of the online programs,
// and bin/carddemo-web, the web application.
val moreStartScripts = mapOf(
    "carddemo-online" to "com.aws.carddemo.online.OnlineCli",
    "carddemo-web" to "com.aws.carddemo.CardDemoApplication",
).map { (name, main) ->
    tasks.register<CreateStartScripts>(name + "StartScripts") {
        applicationName = name
        mainClass = main
        outputDir = layout.buildDirectory.dir("startScripts/$name").get().asFile
        classpath = tasks.startScripts.get().classpath
    }
}

distributions.main {
    contents {
        moreStartScripts.forEach { from(it) { into("bin") } }
    }
}

springBoot {
    mainClass = "com.aws.carddemo.CardDemoApplication"
}

tasks.processResources {
    // The screens are read from the original BMS sources.
    from("../app/bms") {
        include("*.bms")
        into("bms")
    }
    // Its instream data holds the initial sign-on users.
    from("../app/jcl/DUSRSECJ.jcl") {
        into("jcl")
    }
    from(files("../app/data/ASCII", "../app/data/EBCDIC/AWS.M2.CARDDEMO.DALYTRAN.PS.INIT")) {
        into("data")
    }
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
