import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.plugins.quality.Checkstyle
import org.gradle.api.plugins.quality.CheckstyleExtension
import org.gradle.api.plugins.quality.CodeNarcExtension
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.api.tasks.bundling.Zip
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    jacoco
    java
    alias(libs.plugins.spotless)
}

group = "org.odisee"

// Project version. On GitHub Actions the run number is the build number, so a
// build of run 42 has the version 2.6.0-42. That is the shape `make version`
// publishes. A local build has no GITHUB_RUN_NUMBER and the version 2.6.0.
val odiseeBaseVersion = "2.6.0"
extra["odiseeBaseVersion"] = odiseeBaseVersion
val githubRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.trim()?.takeIf { it.isNotEmpty() }
version = if (githubRunNumber == null) odiseeBaseVersion else "$odiseeBaseVersion-$githubRunNumber"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.named<JacocoReport>("jacocoTestReport") {
    reports {
        xml.required.set(true)
    }
}

// google-java-format is the one formatter of Java. Groovy and Kotlin files are not formatted.
// Spotless checks the Java files of every project in one place. Generated sources are under build/.
repositories {
    mavenCentral()
}

spotless {
    java {
        target("*/src/**/*.java", "clients/*/src/**/*.java")
        targetExclude("**/build/**")
        googleJavaFormat(libs.versions.googleJavaFormat.get())
    }
}

subprojects {
    // Checkstyle is the one linter of Java. The rules are in config/checkstyle/checkstyle.xml.
    plugins.withId("java") {
        apply(plugin = "checkstyle")
        extensions.configure<CheckstyleExtension> {
            toolVersion = libs.versions.checkstyle.get()
            configFile = rootProject.file("config/checkstyle/checkstyle.xml")
        }
        // Checkstyle reads hand-written files only, not the generated XML binding sources.
        tasks.withType<Checkstyle>().configureEach {
            exclude("**/generated/**", "**/build/**")
        }
        apply(plugin = "jacoco")
        extensions.configure<JacocoPluginExtension> {
            toolVersion = libs.versions.jacoco.get()
        }
        // One JVM for each test class, so the coverage map of make coverage names the tests that cover a file.
        tasks.named<Test>("test") {
            setForkEvery(1)
        }
    }
    // CodeNarc is the one linter of Groovy. The rules are in config/codenarc/codenarc.groovy.
    plugins.withId("groovy-base") {
        apply(plugin = "codenarc")
        extensions.configure<CodeNarcExtension> {
            toolVersion = libs.versions.codenarc.get()
            configFile = rootProject.file("config/codenarc/codenarc.groovy")
            maxPriority1Violations = 0
            maxPriority2Violations = 0
            maxPriority3Violations = 0
        }
    }
    plugins.withId("java") {
        extensions.configure<JavaPluginExtension> {
            toolchain {
                languageVersion.set(JavaLanguageVersion.of(21))
            }
        }
    }
    // A --tests filter is applied to every project. A project with no match still succeeds.
    tasks.withType<Test>().configureEach {
        filter {
            isFailOnNoMatchingTests = false
        }
        // The JUnit XML and the HTML report of each project go under the root build/,
        // where the artifact report-test of ci.yml collects them.
        reports.junitXml.outputLocation.set(rootProject.layout.buildDirectory.dir("test-results/${project.name}/$name"))
        reports.html.outputLocation.set(rootProject.layout.buildDirectory.dir("reports/tests/${project.name}/$name"))
    }
}
