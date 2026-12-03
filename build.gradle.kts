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
    detektPlugins(project(":detekt-rules"))
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("jd.mg.ships.AppKt")
}

val simulationTag = "simulation"

tasks.test {
    useJUnitPlatform {
        excludeTags(simulationTag)
    }
}

// The opt-in measurements of the bot (tests tagged "simulation"): `./gradlew simulation [-Pseeds=2000]`.
// They are slow, so `check` leaves them out; the tables of results are printed to the console.
tasks.register<Test>("simulation") {
    description = "Runs the opt-in simulations and measurements; -Pseeds=N sets the number of seeds (default 1000)."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags(simulationTag)
    }
    systemProperty("ships.simulation.seeds", providers.gradleProperty("seeds").getOrElse("1000"))
    testLogging {
        showStandardStreams = true
    }
    outputs.upToDateWhen { false }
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
