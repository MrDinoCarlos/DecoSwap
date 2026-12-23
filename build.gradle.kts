plugins { java }

group = "es.mrdino"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.ow2.asm:asm:9.9")
    testCompileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
    options.compilerArgs.add("-parameters")
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version, "apiVersion" to "1.21.4")
    }
    inputs.property("paperFamily", "paper121")
    doLast {
        destinationDir.resolve("decoswap-build.properties").writeText(
            "family=paper121\napi=1.21.4\nrange=1.21.4-1.21.11\njava=21\n"
        )
    }
}

tasks.test { useJUnitPlatform() }

tasks.withType<Jar>().configureEach {
    from(layout.projectDirectory.file("LICENSE")) { into("META-INF") }
    manifest.attributes(
        "Implementation-Version" to project.version,
        "License" to "PolyForm Noncommercial License 1.0.0",
        "License-File" to "META-INF/LICENSE"
    )
}

tasks.jar {
    archiveBaseName.set("DecoSwap")
    archiveClassifier.set("paper-1.21.4-1.21.11")
    manifest.attributes(
        "Minecraft-Versions" to "1.21.4-1.21.11",
        "Paper-API" to "1.21.4-R0.1-SNAPSHOT",
        "Java-Target" to "21"
    )
}

apply(from = "gradle/paper-matrix.gradle.kts")
