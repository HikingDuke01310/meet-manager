
plugins {
    id("java")
    id("application")
}

group = "org.example"
version = "0.0"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    implementation("com.toedter:jcalendar:1.4")
}

application {
    mainClass.set("Main") // Change this if your class has another name
}

tasks.test {
    useJUnitPlatform()
}

// Build a macOS application
tasks.register<Exec>("Mac") {
    dependsOn("installDist")

    val appName = "Free Meet Manager"
    val mainJar = tasks.jar.get().archiveFile.get().asFile.name

    commandLine(

        "jpackage",
        "--type", "app-image",
        "--name", appName,
        "--input", layout.buildDirectory
            .dir("install/${project.name}/lib").get().asFile.absolutePath,
        "--main-jar", mainJar,
        "--main-class", application.mainClass.get(),
        "--dest", layout.buildDirectory
            .dir("macos").get().asFile.absolutePath
    )
}
