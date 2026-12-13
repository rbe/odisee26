import org.gradle.api.tasks.SourceSetContainer
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
    id("org.apache.grails.gradle.grails-web") version "7.2.4"
}

apply(from = rootProject.file("gradle/podman-executable.gradle.kts"))

val podmanExecutable = extra["podmanExecutable"] as String

val grailsVersion: String by project
val libreOfficeVersion: String by project

group = rootProject.group
version = rootProject.version

repositories {
    mavenCentral()
}

// No GSP views, no encodeAs calls, no database, and no respond().
configurations.configureEach {
    exclude(group = "org.apache.grails", module = "grails-gsp")
    exclude(group = "org.apache.grails", module = "grails-layout")
    exclude(group = "org.apache.grails", module = "grails-codecs")
    exclude(group = "org.apache.grails", module = "grails-datasource")
    exclude(group = "org.apache.grails", module = "grails-rest-transforms")
}

dependencies {
    implementation(platform("org.apache.grails:grails-bom:$grailsVersion"))

    implementation("org.apache.grails:grails-core")
    implementation("org.apache.grails:grails-converters")
    implementation("org.apache.grails:grails-databinding")
    implementation("org.apache.grails:grails-services")
    implementation("org.apache.grails:grails-url-mappings")
    implementation("org.apache.grails:grails-interceptors")
    implementation("org.apache.grails:grails-web-boot")
    implementation("org.apache.grails:grails-logging")
    implementation("org.springframework.boot:spring-boot-starter-logging")
    implementation("org.springframework.boot:spring-boot-starter-tomcat")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    implementation("org.apache.groovy:groovy-dateutil")
    implementation("org.apache.groovy:groovy-xml")

    // 26.2 publishes one jar. The old juh/jurt/ridl/unoil coordinates are empty stubs.
    implementation("org.libreoffice:libreoffice:$libreOfficeVersion")
    implementation("org.libreoffice:unoloader:$libreOfficeVersion")
    implementation(libs.pdfbox)
    implementation(libs.awssdk.s3)
    implementation(libs.awssdk.urlConnectionClient)

    testImplementation("org.apache.grails:grails-testing-support-web")
    testImplementation("org.apache.groovy:groovy-test")
    testImplementation("org.springframework.security:spring-security-test")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine")
}

val sourceSets = extensions.getByType(SourceSetContainer::class.java)

tasks.named<BootRun>("bootRun") {
    jvmArgs("-Dspring.output.ansi.enabled=always", "-XX:TieredStopAtLevel=1", "-Xmx1024m")
    sourceResources(sourceSets.getByName("main"))
    val springProfilesActive = "spring.profiles.active"
    systemProperty(springProfilesActive, System.getProperty(springProfilesActive))
    systemProperty("ODISEE_HOME", file("src/main/container").absolutePath)
}

val odiseeTestHome = layout.buildDirectory.dir("odisee-test-home")

tasks.named<Test>("test") {
    dependsOn(tasks.named("compileTestGroovy"))
    systemProperty("ODISEE_HOME", odiseeTestHome.get().asFile.absolutePath)
    // Talks to LibreOffice. Run it with libreOfficeTest.
    exclude("**/GenerationBasisTest.class")
    exclude("**/InstructionPathsTest.class")
    // Talks to MinIO. Run it with minioTest.
    exclude("**/MinioStoreTest.class")
    doFirst {
        odiseeTestHome.get().asFile.mkdirs()
    }
}

val libreOfficeImageDir = layout.buildDirectory.dir("container/libreoffice-test")

tasks.register<Sync>("prepareLibreOfficeImage") {
    group = "Odisee"
    description = "Stage the LibreOffice test image context with Odisee.oxt"
    dependsOn(":oxt:buildExtension")
    from("src/test/container/libreoffice")
    from("src/main/container/Containerfile") {
        rename { "Containerfile.service" }
    }
    from(rootProject.file("oxt/Odisee/dist/Odisee.oxt"))
    into(libreOfficeImageDir)
}

tasks.register<Exec>("buildOfficeStage") {
    group = "Odisee"
    description = "Build the stage office of the service image: LibreOffice, the JRE, and Odisee.oxt."
    dependsOn("prepareLibreOfficeImage")
    workingDir(libreOfficeImageDir)
    commandLine(
        podmanExecutable,
        "build",
        "--target", "office",
        "-f", "Containerfile.service",
        "-t", "odisee-office:local",
        ".",
    )
}

tasks.register<Exec>("buildLibreOfficeImage") {
    group = "Odisee"
    description = "Build the headless LibreOffice image used by libreOfficeTest from the stage office of the service image."
    dependsOn("buildOfficeStage")
    workingDir(libreOfficeImageDir)
    commandLine(podmanExecutable, "build", "-t", "odisee-libreoffice-test:local", ".")
}

fun shellQuote(text: String): String = "'" + text.replace("'", "'\\''") + "'"

val podmanBin = shellQuote(podmanExecutable)

// Shell functions for the ready check of a started container.
val readyFunctions = """
    port_open() {
        bash -c "echo >/dev/tcp/127.0.0.1/${'$'}1" 2>/dev/null
    }
    # http_ok URL PORT: curl or python3 asks the URL. Without both, an open port counts.
    # Both accept the self-signed certificate of the odisee image.
    http_ok() {
        if command -v curl >/dev/null 2>&1; then
            curl -fsSk "${'$'}1" >/dev/null 2>&1
        elif command -v python3 >/dev/null 2>&1; then
            python3 -c 'import ssl, sys, urllib.request; urllib.request.urlopen(sys.argv[1], timeout=2, context=ssl._create_unverified_context())' "${'$'}1" 2>/dev/null
        else
            port_open "${'$'}2"
        fi
    }
""".trimIndent()

// The one shape of a task that starts a container: run the start commands, ask the
// ready check once per second, and after the last second print the diagnosis and fail.
fun startAndWait(
    start: String,
    ready: String,
    seconds: Int,
    failure: String,
    diagnosis: List<String>,
): List<String> {
    val script = listOf(
        "set -eu",
        readyFunctions,
        start.trimIndent(),
        "for i in ${'$'}(seq 1 $seconds); do",
        "if ${ready.trimIndent()}; then exit 0; fi",
        "sleep 1",
        "done",
        "echo ${shellQuote(failure)} >&2",
    ) + diagnosis.map { "$it >&2 || true" } + "exit 1"
    return listOf("bash", "-lc", script.joinToString("\n"))
}

tasks.register<Exec>("startLibreOffice") {
    group = "Odisee"
    description = "Run LibreOffice in Podman on port 2002, with ODISEE_HOME mounted at the same path"
    dependsOn("buildLibreOfficeImage")
    val homeProvider = odiseeTestHome
    doFirst {
        homeProvider.get().asFile.mkdirs()
    }
    val home = shellQuote(odiseeTestHome.get().asFile.absolutePath)
    commandLine(
        startAndWait(
            // Publish the port. --network host stays inside the Podman machine on macOS,
            // so 127.0.0.1:2002 on the Mac never opens. The home is mounted at the same
            // path so the file URL the server sends is the file LibreOffice opens.
            start = """
                mkdir -p $home
                $podmanBin rm -f odisee-lo-test >/dev/null 2>&1 || true
                $podmanBin run -d --name odisee-lo-test \
                    -p 127.0.0.1:2002:2002 \
                    -v $home:$home \
                    odisee-libreoffice-test:local
            """,
            // Podman accepts a connection on the published port before soffice listens.
            // So ask inside the container first, then ask the published port.
            ready = """
                $podmanBin exec odisee-lo-test bash -c 'exec 3<>/dev/tcp/127.0.0.1/2002' 2>/dev/null \
                    && { python3 -c 'import socket; s=socket.create_connection(("127.0.0.1",2002),2); s.close()' 2>/dev/null \
                        || nc -z 127.0.0.1 2002 2>/dev/null; }
            """,
            seconds = 90,
            failure = "LibreOffice did not open port 2002",
            diagnosis = listOf(
                "$podmanBin ps -a --filter name=odisee-lo-test",
                "$podmanBin logs odisee-lo-test",
            ),
        ),
    )
}

// compose.yaml is the one place that names the MinIO and the Keycloak image.
fun composeImage(service: String): String {
    val lines = file("src/main/container/compose.yaml").readLines()
    val start = lines.indexOf("  $service:")
    require(start >= 0) { "compose.yaml has no service $service" }
    return lines.drop(start + 1)
        .takeWhile { it.startsWith("    ") || it.isBlank() }
        .first { it.trim().startsWith("image:") }
        .substringAfter("image:")
        .trim()
}

val minioImage = composeImage("minio")

tasks.register<Exec>("startMinio") {
    group = "Odisee"
    description = "Run MinIO in Podman on 127.0.0.1:9000 for minioTest"
    commandLine(
        startAndWait(
            start = """
                $podmanBin rm -f odisee-minio-test >/dev/null 2>&1 || true
                $podmanBin run -d --name odisee-minio-test \
                    -p 127.0.0.1:9000:9000 \
                    -e MINIO_ROOT_USER=odisee \
                    -e MINIO_ROOT_PASSWORD=odisee-secret \
                    $minioImage \
                    server /tmp/minio --console-address :9001
            """,
            ready = "http_ok http://127.0.0.1:9000/minio/health/live 9000",
            seconds = 60,
            failure = "MinIO did not open http://127.0.0.1:9000/minio/health/live",
            diagnosis = listOf("$podmanBin logs odisee-minio-test"),
        ),
    )
}

tasks.register<Test>("minioTest") {
    group = "Odisee"
    description = "Store one object in MinIO and read it back. Not part of the default test task."
    dependsOn("startMinio", "testClasses")
    val testSourceSet = sourceSets.getByName("test")
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    include("**/MinioStoreTest.class")
    systemProperty("ODISEE_HOME", odiseeTestHome.get().asFile.absolutePath)
    systemProperty("odisee.minio.endpoint", "http://127.0.0.1:9000")
    systemProperty("odisee.minio.region", "us-east-1")
    systemProperty("odisee.minio.bucket", "odisee")
    systemProperty("odisee.minio.accessKey", "odisee")
    systemProperty("odisee.minio.secret", "odisee-secret")
    doFirst {
        odiseeTestHome.get().asFile.mkdirs()
    }
}

// Same tag as src/main/container/compose.yaml.
val keycloakImage = composeImage("keycloak")

tasks.register<Test>("libreOfficeTest") {
    group = "Odisee"
    description = "Tests 1-3 and one request per instruction against LibreOffice in Podman"
    dependsOn("startLibreOffice", "testClasses")
    val testSourceSet = sourceSets.getByName("test")
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    include("**/GenerationBasisTest.class")
    include("**/InstructionPathsTest.class")
    systemProperty("ODISEE_HOME", odiseeTestHome.get().asFile.absolutePath)
    systemProperty("odisee.containerVar", file("src/main/container/var").absolutePath)
    systemProperty("odisee.libreoffice.port", "2002")
    // A failed test prints its message, so the CI log states the reason.
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

val imageBuildDir = layout.buildDirectory.dir("container/odisee")

tasks.register<Copy>("prepareOdiseeImage") {
    group = "Odisee"
    description = "Stage the service image context with the JAR, Odisee.oxt, and the license texts"
    dependsOn(tasks.named("bootJar"), ":oxt:buildExtension")
    doFirst {
        imageBuildDir.get().asFile.resolve("var").deleteRecursively()
    }
    from("src/main/container") {
        exclude("var/**")
    }
    from(tasks.named("bootJar"))
    from(rootProject.file("oxt/Odisee/dist/Odisee.oxt"))
    // The license texts of Odisee and of the products it ships with, as in the zip.
    from(rootProject.file("documentation/src/docs/asciidoc/LICENSE")) {
        into("licenses")
    }
    into(imageBuildDir)
}

tasks.register<Exec>("buildOdiseeImage") {
    group = "Odisee"
    description = "Build the Odisee service image. Requires Podman. Not part of the default build."
    dependsOn("prepareOdiseeImage")
    workingDir(imageBuildDir)
    commandLine(
        podmanExecutable,
        "build",
        "-t", "odisee/odisee:$version",
        "-t", "odisee/webservice:$version",
        ".",
    )
}

tasks.register<Exec>("startStack") {
    group = "Odisee"
    description = "Build the Odisee image and start odisee, minio, and keycloak. Not part of the default build."
    dependsOn("buildOdiseeImage")
    val compose = "$podmanBin compose -p odisee -f ${shellQuote(file("src/main/container/compose.yaml").absolutePath)}"
    commandLine(
        startAndWait(
            start = """
                export VERSION=${shellQuote(version.toString())}
                $compose up -d
            """,
            ready = """
                http_ok http://127.0.0.1:9000/minio/health/live 9000 \
                    && http_ok http://127.0.0.1:8180/realms/odisee/.well-known/openid-configuration 8180 \
                    && http_ok https://127.0.0.1:8448/odisee/ready 8448
            """,
            seconds = 180,
            failure = "odisee, minio, or keycloak did not become ready",
            diagnosis = listOf("$compose ps", "$compose logs --tail 80"),
        ),
    )
}

fun odiseeContainerCommand(action: String, images: List<String> = emptyList()): List<String> {
    val script = rootProject.file("gradle/odisee-containers.sh").absolutePath
    val composeDir = file("src/main/container").absolutePath
    return listOf("bash", script, action, podmanExecutable, composeDir, version.toString()) + images
}

tasks.register<Exec>("stopOdisee") {
    group = "Odisee"
    description = "Stop odisee-lo-test, odisee-minio-test, and the odisee compose project. A missing container is success."
    commandLine = odiseeContainerCommand("stop")
}

tasks.register<Exec>("removeOdiseeContainers") {
    group = "Odisee"
    description = "Remove the test containers with podman rm -f and the compose project with podman compose down. A missing container is success."
    commandLine = odiseeContainerCommand("rm")
}

tasks.register<Exec>("cleanOdiseeImages") {
    group = "Odisee"
    description = "Remove the LibreOffice test image and its stage image, the MinIO and Keycloak images, and the service image startStack builds. A missing image is success."
    dependsOn("removeOdiseeContainers")
    commandLine = odiseeContainerCommand("images", listOf(
        "odisee-libreoffice-test:local",
        "odisee-office:local",
        minioImage,
        keycloakImage,
        "odisee/odisee:$version",
        "odisee/webservice:$version",
    ))
}
