plugins {
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":modules:persistence-jpa"))
    implementation(project(":modules:application"))
    implementation(project(":modules:security"))
    implementation(project(":modules:admin-api"))
    implementation(project(":modules:flags-api"))
    implementation(project(":modules:worker"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("io.micrometer:micrometer-registry-prometheus")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("com.h2database:h2")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    archiveFileName.set("flagkit-monolith.jar")
}
