plugins {
    `maven-publish`
}

group = "com.github.MirzaUkas"
version = providers.gradleProperty("version").getOrElse("0.1.0")

dependencies {
    api("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation(kotlin("test"))
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = "flagkit"
        }
    }
}
