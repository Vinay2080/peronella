import com.diffplug.gradle.spotless.SpotlessExtension
import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsExtension
import com.github.spotbugs.snom.SpotBugsTask
import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import net.ltgt.gradle.errorprone.errorprone
import net.ltgt.gradle.nullaway.nullaway
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    id("org.springframework.boot") version "4.2.0" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
    id("com.diffplug.spotless") version "8.12.0" apply false
    id("net.ltgt.errorprone") version "5.2.0" apply false
    id("net.ltgt.nullaway") version "3.3.0" apply false
    id("com.github.spotbugs") version "6.5.15" apply false
}

allprojects {
    group = "db.peronella"
    version = "0.0.1-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "io.spring.dependency-management")
    apply(plugin = "com.diffplug.spotless")
    apply(plugin = "net.ltgt.errorprone")
    apply(plugin = "net.ltgt.nullaway")
    apply(plugin = "com.github.spotbugs")

    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(25)
        }
    }

    configure<DependencyManagementExtension> {
        imports {
            mavenBom(SpringBootPlugin.BOM_COORDINATES)
            mavenBom("org.springframework.cloud:spring-cloud-dependencies:2026.0.0")
        }
    }

    dependencies {
        "implementation"("org.jspecify:jspecify:1.0.0")
        "errorprone"("com.google.errorprone:error_prone_core:2.53.0")
        "errorprone"("com.uber.nullaway:nullaway:0.14.4")
        "spotbugsPlugins"("com.h3xstream.findsecbugs:findsecbugs-plugin:1.14.0")
    }

    configure<SpotlessExtension> {
        java {
            palantirJavaFormat()
            removeUnusedImports()
            formatAnnotations()
            trimTrailingWhitespace()
            endWithNewline()
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.errorprone {
            disableWarningsInGeneratedCode = true
            nullaway {
                onlyNullMarked = true
                jspecifyMode = true
                error()
            }
        }
    }

    tasks.named<JavaCompile>("compileTestJava").configure {
        options.errorprone {
            nullaway {
                disable()
            }
        }
    }

    configure<SpotBugsExtension> {
        effort = Effort.MAX
        reportLevel = Confidence.MEDIUM
        excludeFilter = rootProject.file("config/spotbugs/spotbugs-exclude.xml")
    }

    tasks.withType<SpotBugsTask>().configureEach {
        reports.create("html") {
            required = true
        }
    }

    tasks.named<SpotBugsTask>("spotbugsTest").configure {
        enabled = false
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        systemProperty("user.timezone", "UTC")
    }
}
