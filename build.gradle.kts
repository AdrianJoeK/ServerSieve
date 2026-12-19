plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-velocity") version "3.1.0"
}

group = "xyz.adrian_kilgour.serversieve"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:4.4.1-SNAPSHOT")
    annotationProcessor("com.velocitypowered:velocity-api:4.4.1-SNAPSHOT")
    implementation("dev.dejvokep:boosted-yaml:1.3.8")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks {
    shadowJar {
        archiveClassifier.set("")
        relocate("dev.dejvokep.boostedyaml", "${project.group}.libs.boostedyaml")
    }
    build {
        dependsOn(shadowJar)
    }
    runVelocity {
        velocityVersion("4.4.1-SNAPSHOT")
    }
}