plugins {
    kotlin("jvm") version "2.0.21"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

application {
    // App.kt arrives in a later PR, so `run` does not work yet.
    mainClass.set("jd.mg.ships.AppKt")
}

tasks.test {
    useJUnitPlatform()
}
