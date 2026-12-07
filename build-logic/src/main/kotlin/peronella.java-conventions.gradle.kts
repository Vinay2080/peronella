import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsTask
import net.ltgt.gradle.errorprone.errorprone
import net.ltgt.gradle.nullaway.nullaway
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    id("io.spring.dependency-management")
    id("com.diffplug.spotless")
    id("net.ltgt.errorprone")
    id("net.ltgt.nullaway")
    id("com.github.spotbugs")
}

group = "db.peronella"
version = "0.0.1-SNAPSHOT"

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

dependencyManagement {
    imports {
        mavenBom(SpringBootPlugin.BOM_COORDINATES)
        mavenBom(libs.findLibrary("spring-cloud-dependencies").get().get().toString())
    }
}

dependencies {
    implementation(libs.findLibrary("jspecify").get())
    errorprone(libs.findLibrary("errorprone-core").get())
    errorprone(libs.findLibrary("nullaway").get())
    spotbugsPlugins(libs.findLibrary("findsecbugs-plugin").get())
}

spotless {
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

spotbugs {
    effort = Effort.MAX
    reportLevel = Confidence.MEDIUM
    excludeFilter = isolated.rootProject.projectDirectory.file("config/spotbugs/spotbugs-exclude.xml")
}

tasks.withType<SpotBugsTask>().configureEach {
    reports.create("html") {
        required = true
    }
}

tasks.named<SpotBugsTask>("spotbugsTest").configure {
    enabled = false
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("user.timezone", "UTC")
}
