plugins {
    kotlin("jvm") version "2.0.21"
    application
    id("org.jlleitschuh.gradle.ktlint") version "13.1.0"
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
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

detekt {
    buildUponDefaultConfig = true
    config.setFrom(file("detekt.yml"))
}

// Bot.kt under tournament/api is the organiser's contract and must stay untouched, so no tool checks it.
val contractDir = "jd/mg/ships/tournament/api"

ktlint {
    filter {
        exclude { it.file.invariantSeparatorsPath.contains(contractDir) }
    }
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    exclude("**/tournament/api/**")
}
