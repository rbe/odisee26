import org.gradle.api.tasks.bundling.Jar

plugins {
    java
    alias(libs.plugins.xjc)
}

group = rootProject.group
version = rootProject.version

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.jakarta.xmlBindApi)
    implementation(libs.jakarta.activationApi)
    implementation(libs.jaxb.runtime)
    implementation(libs.slf4j.api)
    testImplementation(libs.junit)
    testImplementation(libs.pdfbox)
    testRuntimeOnly(libs.slf4j.simple)
}

tasks.named<Test>("test") {
    exclude("**/OdiseeClientLocalTest.class")
}

tasks.register<Test>("javaClientOfficeTest") {
    group = "Odisee"
    description = "Java client requests and the request files of var/request against a local server and LibreOffice"
    val webserviceProject = project(":webservice")
    dependsOn(
        webserviceProject.tasks.named("startLibreOffice"),
        webserviceProject.tasks.named("bootJar"),
        tasks.named("testClasses"),
    )
    val testSourceSet = sourceSets.named("test").get()
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    include("**/OdiseeClientLocalTest.class")
    useJUnit()
    maxParallelForks = 1
    // A failed test prints its message, so the CI log states the reason.
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    val bootJar = webserviceProject.tasks.named("bootJar", Jar::class)
    systemProperty(
        "odisee.home",
        webserviceProject.layout.buildDirectory.dir("odisee-test-home").get().asFile.absolutePath,
    )
    systemProperty("odisee.serverJar", bootJar.get().archiveFile.get().asFile.absolutePath)
    systemProperty("odisee.libreoffice.port", "2002")
    systemProperty(
        "odisee.containerVar",
        webserviceProject.file("src/main/container/var").absolutePath,
    )
    systemProperty(
        "odisee.serverLog",
        rootProject.layout.buildDirectory.file("logs/java-client-server.log").get().asFile.absolutePath,
    )
}

// The request schema of the webservice is the only copy. xjc reads it next to bindings.xjb.
val clientSchemaDir = layout.buildDirectory.dir("schema")

val prepareClientSchema = tasks.register<Sync>("prepareClientSchema") {
    group = "Odisee"
    description = "Stage request.xsd of the webservice and bindings.xjb for xjc"
    from(project(":webservice").file("src/main/resources/xml/v2/request.xsd"))
    from("src/main/schema/bindings.xjb")
    into(clientSchemaDir)
}

extensions.configure<com.github.bjornvester.xjc.XjcExtension>("xjc") {
    xsdDir.set(clientSchemaDir)
    bindingFiles.from(prepareClientSchema.map { it.destinationDir.resolve("bindings.xjb") })
}

tasks.named("xjc") {
    dependsOn(prepareClientSchema)
}
