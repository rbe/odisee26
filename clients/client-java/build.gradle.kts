import org.gradle.api.tasks.bundling.Jar

plugins {
    java
    id("com.github.bjornvester.xjc") version "1.9.1"
}

group = rootProject.group
version = rootProject.version

repositories {
    mavenCentral()
}

dependencies {
    implementation("jakarta.xml.bind:jakarta.xml.bind-api:4.0.4")
    implementation("jakarta.activation:jakarta.activation-api:2.1.4")
    implementation("org.glassfish.jaxb:jaxb-runtime:4.0.6")
    implementation("org.slf4j:slf4j-api:2.0.17")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.apache.pdfbox:pdfbox:3.0.8")
    testRuntimeOnly("org.slf4j:slf4j-simple:2.0.17")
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
        layout.buildDirectory.file("java-client-server.log").get().asFile.absolutePath,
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
