plugins {
    `java-library`
}

dependencies {
    api("org.springframework:spring-web")

    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("com.tngtech.archunit:archunit-junit6:1.5.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
