plugins {
    application
}

dependencies {
    implementation(project(":sdk"))
}

application {
    mainClass.set("com.flagkit.android.sample.MainKt")
}
