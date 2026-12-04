plugins {
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":modules:persistence-jpa"))
    implementation(project(":modules:application"))
    implementation(project(":modules:security"))
    implementation(project(":modules:worker"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("com.h2database:h2")
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    archiveFileName.set("flagkit-worker.jar")
}
