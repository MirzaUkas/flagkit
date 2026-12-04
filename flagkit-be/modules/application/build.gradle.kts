dependencies {
    api(project(":modules:domain"))
    api(project(":modules:evaluation-engine"))
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
    implementation("org.springframework.security:spring-security-crypto")
}
