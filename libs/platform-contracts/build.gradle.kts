plugins {
    id("peronella.java-conventions")
    `java-library`
}

dependencies {
    api(libs.jspecify)
    api("org.springframework:spring-web")

    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("tools.jackson.core:jackson-databind")
    testImplementation(libs.archunit.junit6)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
