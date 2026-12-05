plugins {
    `java-library`
}

dependencies {
    api("org.springframework:spring-web")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
