import groovy.json.JsonOutput
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService

data class PaperCheck(val id: String, val dependency: String, val release: Int)
data class PaperExport(val id: String, val family: String, val range: String, val api: String, val release: Int)

val sourceSets = the<SourceSetContainer>()
val toolchains = the<JavaToolchainService>()
val matrix = listOf(
    PaperCheck("1215", "1.21.5-R0.1-SNAPSHOT", 21),
    PaperCheck("1216", "1.21.6-R0.1-SNAPSHOT", 21),
    PaperCheck("1217", "1.21.7-R0.1-SNAPSHOT", 21),
    PaperCheck("1218", "1.21.8-R0.1-SNAPSHOT", 21),
    PaperCheck("1219", "1.21.9-R0.1-SNAPSHOT", 21),
    PaperCheck("12110", "1.21.10-R0.1-SNAPSHOT", 21),
    PaperCheck("12111", "1.21.11-R0.1-SNAPSHOT", 21),
    PaperCheck("2611", "26.1.1.build.29-alpha", 25),
    PaperCheck("261", "26.1.2.build.74-stable", 25),
    PaperCheck("262", "26.2.build.135-stable", 25),
    PaperCheck("263", "26.3.build.223-stable", 25),
    PaperCheck("264", "26.4.build.71-alpha", 25),
    PaperCheck("2641", "26.4.1.build.85-alpha", 25)
)
val exports = listOf(
    PaperExport("121", "paper121", "1.21.4-1.21.11", "1.21.4", 21),
    PaperExport("261", "paper261", "26.1.x", "26.1", 25),
    PaperExport("262", "paper262", "26.2.x", "26.2", 25),
    PaperExport("263", "paper263", "26.3.x", "26.3", 25),
    PaperExport("264", "paper264", "26.4.x", "26.4", 25)
)
val compiled = matrix.associate { target ->
    val api = configurations.create("paper${target.id}Api") {
        isCanBeConsumed = false
        attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_API))
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, target.release)
    }
    dependencies.add(api.name, "io.papermc.paper:paper-api:${target.dependency}")
    target.id to tasks.register<JavaCompile>("compilePaper${target.id}") {
        group = "verification"
        description = "Compile all plugin sources against Paper ${target.dependency}."
        source(sourceSets["main"].allJava)
        classpath = api
        destinationDirectory.set(layout.buildDirectory.dir("paper-matrix/${target.id}/main"))
        javaCompiler.set(toolchains.compilerFor {
            languageVersion.set(JavaLanguageVersion.of(if (target.release == 21) 21 else 26))
        })
        options.release.set(target.release)
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }
}
val resources = exports.filter { it.release == 25 }.associate { target ->
    target.id to tasks.register<ProcessResources>("processPaper${target.id}Resources") {
        from(sourceSets["main"].resources)
        destinationDir = layout.buildDirectory.dir("paper-matrix/${target.id}/resources").get().asFile
        inputs.property("version", project.version.toString())
        inputs.property("family", target.family)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version, "apiVersion" to target.api)
        }
        doLast {
            destinationDir.resolve("decoswap-build.properties").writeText(
                "family=${target.family}\napi=${target.api}\nrange=${target.range}\njava=${target.release}\n"
            )
        }
    }
}
tasks.named<Test>("test") {
    systemProperty("decoswap.main.classes", sourceSets["main"].output.classesDirs.asPath)
}
val checks = matrix.map { target ->
    val runtime = configurations.create("paper${target.id}TestRuntime") {
        isCanBeConsumed = false
        extendsFrom(configurations["testImplementation"], configurations["testRuntimeOnly"])
        attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, target.release)
    }
    dependencies.add(runtime.name, "io.papermc.paper:paper-api:${target.dependency}")
    val testApi = configurations.create("paper${target.id}TestCompile") {
        isCanBeConsumed = false
        extendsFrom(configurations["testImplementation"], configurations["testCompileOnly"])
        attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_API))
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, target.release)
    }
    dependencies.add(testApi.name, "io.papermc.paper:paper-api:${target.dependency}")
    val modern = target.release == 25
    val artifactId = when (target.id) {
        "2611" -> "261"
        "2641" -> "264"
        else -> target.id
    }
    val mainClasses = if (modern) compiled.getValue(artifactId).flatMap { it.destinationDirectory }
        else layout.buildDirectory.dir("classes/java/main")
    val resourceDir = if (modern) layout.buildDirectory.dir("paper-matrix/${artifactId}/resources")
        else layout.buildDirectory.dir("resources/main")
    val testCompile = if (modern) tasks.register<JavaCompile>("compilePaper${target.id}Tests") {
        dependsOn(compiled.getValue(artifactId))
        source(sourceSets["test"].allJava)
        classpath = files(mainClasses, testApi)
        destinationDirectory.set(layout.buildDirectory.dir("paper-matrix/${target.id}/test"))
        javaCompiler.set(toolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(26)) })
        options.release.set(25)
        options.encoding = "UTF-8"
    } else null
    tasks.register<Test>("testPaper${target.id}") {
        group = "verification"
        description = "Run the regression and API linkage suites against Paper ${target.dependency}."
        useJUnitPlatform()
        if (modern) {
            dependsOn(requireNotNull(testCompile), resources.getValue(artifactId))
            testClassesDirs = files(testCompile!!.flatMap { it.destinationDirectory })
        } else {
            dependsOn(tasks.named("testClasses"))
            testClassesDirs = sourceSets["test"].output.classesDirs
        }
        classpath = files(testClassesDirs, mainClasses, resourceDir, runtime)
        javaLauncher.set(toolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(if (modern) 26 else 21))
        })
        systemProperty("decoswap.main.classes", mainClasses.get().asFile.absolutePath)
        inputs.property("paperApi", target.dependency)
        shouldRunAfter(tasks.named("test"))
    }
}
val compileMatrix = tasks.register("compilePaperMatrix") {
    group = "verification"
    description = "Compile against every supported Paper API line."
    dependsOn(tasks.named("compileJava"), compiled.values)
}
val checkMatrix = tasks.register("checkPaperMatrix") {
    group = "verification"
    description = "Run API compilation, binary linkage, and regression checks for the Paper matrix."
    dependsOn(compileMatrix, tasks.named("test"), checks)
}
tasks.named("check") { dependsOn(checkMatrix) }

val jars = exports.associate { target ->
    if (target.release == 21) target.id to tasks.named<Jar>("jar")
    else target.id to tasks.register<Jar>("jarPaper${target.id}") {
        dependsOn(compiled.getValue(target.id), resources.getValue(target.id))
        from(compiled.getValue(target.id).flatMap { it.destinationDirectory })
        from(resources.getValue(target.id).map { it.destinationDir })
        archiveBaseName.set("DecoSwap")
        archiveClassifier.set("paper-${target.range}")
        manifest.attributes(
            "Minecraft-Versions" to target.range,
            "Paper-API" to matrix.single { it.id == target.id }.dependency,
            "Java-Target" to target.release.toString()
        )
    }
}
tasks.named("assemble") { dependsOn(jars.values) }

val sourceArchive = tasks.register<Zip>("sourceDistribution") {
    group = "distribution"
    description = "Package the complete sources, tests, build scripts, documentation, and license."
    archiveFileName.set("DecoSwap-${project.version}-source.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(rootDir) {
        include("src/**", "gradle/**", "gradlew", "gradlew.bat", "build.gradle.kts",
            "settings.gradle.kts", "gradle.properties", "LICENSE", "*.md", "CHANGELOG_DISCORD_EN.txt")
        exclude("**/.gradle/**", "**/build/**")
    }
}
val exportRoot = layout.buildDirectory.dir("exports/DecoSwap-${project.version}")
val prepareExports = tasks.register<Sync>("preparePaperExports") {
    group = "distribution"
    dependsOn(checkMatrix, jars.values, sourceArchive, tasks.named("sourcesJar"))
    into(exportRoot)
    exports.forEach { target ->
        from(jars.getValue(target.id).flatMap { it.archiveFile }) { into("paper-${target.range}") }
    }
    from(tasks.named<Jar>("sourcesJar").flatMap { it.archiveFile }) { into("sources") }
    from(sourceArchive.flatMap { it.archiveFile }) { into("sources") }
    from("LICENSE", "CHANGELOG.md", "CHANGELOG_DISCORD_EN.txt", "EXPORTS.md")
    doFirst {
        listOf("CHANGELOG.md", "CHANGELOG_DISCORD_EN.txt", "EXPORTS.md").forEach {
            require(file(it).isFile) { "Missing release document: $it" }
        }
    }
    doLast {
        val root = exportRoot.get().asFile
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        val lanes = listOf("1214" to "1.21.4-R0.1-SNAPSHOT") + matrix.map { it.id to it.dependency }
        val results = lanes.map { (id, dependency) ->
            val taskName = if (id == "1214") "test" else "testPaper$id"
            val reports = layout.buildDirectory.dir("test-results/$taskName").get().asFile
                .listFiles { f -> f.name.startsWith("TEST-") && f.extension == "xml" }?.toList().orEmpty()
            require(reports.isNotEmpty()) { "No test reports for $dependency" }
            val totals = intArrayOf(0, 0, 0, 0)
            reports.forEach {
                val element = factory.newDocumentBuilder().parse(it).documentElement
                listOf("tests", "failures", "errors", "skipped").forEachIndexed { index, name ->
                    totals[index] += element.getAttribute(name).toInt()
                }
            }
            require(totals[1] == 0 && totals[2] == 0 && totals[3] == 0) { "Unsuccessful matrix lane $dependency" }
            mapOf("paperApi" to dependency, "tests" to totals[0], "failures" to totals[1],
                "errors" to totals[2], "skipped" to totals[3], "liveServerTest" to false)
        }
        val metadata = mapOf("plugin" to "DecoSwap", "version" to project.version.toString(),
            "license" to "PolyForm-Noncommercial-1.0.0", "checks" to results,
            "targets" to exports.map { mapOf("minecraft" to it.range, "minimumJava" to it.release,
                "file" to "paper-${it.range}/DecoSwap-${project.version}-paper-${it.range}.jar") })
        root.resolve("compatibility-report.json").writeText(JsonOutput.prettyPrint(JsonOutput.toJson(metadata)) + "\n")
        root.resolve("README.txt").writeText(
            "DecoSwap ${project.version}\n\n" +
            "Choose ONE JAR matching your Paper version. Replace the previous DecoSwap JAR and restart.\n" +
            exports.joinToString("\n") { "Paper ${it.range}: paper-${it.range}/ (Java ${it.release}+)" } +
            "\n\nSources are in sources/. License: LICENSE. Changelog: CHANGELOG.md.\n" +
            "See compatibility-report.json for API compilation/linkage and simulated regression checks.\n" +
            "These checks do not launch a live Paper server. See EXPORTS.md for validation scope.\n"
        )
        val hashes = root.walkTopDown().filter { it.isFile && it.name != "SHA256SUMS.txt" }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }.map {
                val digest = MessageDigest.getInstance("SHA-256").digest(it.readBytes())
                    .joinToString("") { b -> "%02x".format(b) }
                "$digest  ${it.relativeTo(root).invariantSeparatorsPath}"
            }.toList()
        root.resolve("SHA256SUMS.txt").writeText(hashes.joinToString("\n", postfix = "\n"))
    }
}
val exportArchive = tasks.register<Zip>("paperExportArchive") {
    dependsOn(prepareExports)
    archiveFileName.set("DecoSwap-${project.version}-paper-exports.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(exportRoot)
}
tasks.register("exportRelease") {
    group = "distribution"
    description = "Verify and export five Paper-family JARs, full sources, documentation, and SHA-256 hashes."
    dependsOn(exportArchive)
}
