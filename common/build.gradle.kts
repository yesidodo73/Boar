plugins {
    `maven-publish`
}

dependencies {
    api(project(":api"))
    compileOnlyApi(libs.lombok)
    annotationProcessor(libs.lombok)

    compileOnlyApi(libs.protocol)

    compileOnly(libs.fastutil)
    compileOnly(libs.guava)

    compileOnly(libs.gson)
    testImplementation(libs.gson)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.protocol)
    testRuntimeOnly(libs.junit.platform.launcher)

    implementation(libs.fastutil)

    implementation(libs.jackson.yaml)
}

tasks.test {
    useJUnitPlatform()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}
