dependencies {
    implementation(project(":modules:application"))
    implementation(project(":modules:persistence-jpa"))
    implementation(project(":modules:security"))
    implementation("org.springframework.security:spring-security-crypto")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.security:spring-security-core")
}
