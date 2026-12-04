import org.apache.tools.ant.filters.ReplaceTokens
import java.lang.module.ModuleDescriptor
import java.time.Year

plugins {
    `java-library`
    alias(libs.plugins.indra)
    alias(libs.plugins.indra.git)
    alias(libs.plugins.indra.sonatype)
    alias(libs.plugins.indra.licenser)
}

val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    api(libs.netty.codec.base)
    api(libs.netty.handler)
    api(libs.netty.handler.proxy)
    api(libs.jspecify)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.hamcrest)
    testImplementation(libs.mockito)
    mockitoAgent(libs.mockito) { isTransitive = false }
}

indra {
    javaVersions {
        target(25)
    }

    github("KittehOrg", "KittehIRCClientLib") {
        ci(true)
    }
    mitLicense()

    configurePublications {
        pom {
            name = "Kitteh IRC Client Library"
            url = "https://kitteh.org/irc-client-library/"
            inceptionYear = "2013"
            organization {
                name = "Kitteh"
                url = "https://kitteh.dev"
            }
            developers {
                developer {
                    id = "mbaxter"
                    name = "Matt Baxter"
                    email = "matt@kitteh.org"
                    url = "https://kitteh.dev"
                    organization = "Kitteh"
                    organizationUrl = "https://kitteh.dev"
                }
            }
        }
    }
}

// License headers: main sources (and the Version template) only, never tests.
indraSpotlessLicenser {
    licenseHeaderFile(rootProject.file("LICENSE"))
    newLine(false)
}

spotless {
    // Leave line endings alone: Windows checkouts are CRLF, everywhere else LF.
    lineEndings = com.diffplug.spotless.LineEnding.PRESERVE
    java {
        target("src/main/java/org/kitteh/**/*.java", "src/main/java-templates/org/kitteh/**/*.java")
        targetExclude("src/main/java/org/kitteh/irc/lib/mbassador/**")
    }
}

// Generates util.Version with the project version baked in.
val generateVersion = tasks.register<Copy>("generateVersion") {
    val projectVersion = project.version.toString()
    inputs.property("version", projectVersion)
    from("src/main/java-templates")
    into(layout.buildDirectory.dir("generated/sources/version/java/main"))
    filter<ReplaceTokens>("tokens" to mapOf("version" to projectVersion))
}

sourceSets.main {
    java.srcDir(generateVersion)
}

tasks.test {
    val agent: FileCollection = mockitoAgent
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-javaagent:${agent.singleFile.absolutePath}")
    })
    testLogging {
        quiet {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}

// Maven-style META-INF/maven/<group>/<artifact>/pom.xml + pom.properties
val generatePomProperties = tasks.register("generatePomProperties") {
    val props = mapOf("artifactId" to project.name, "groupId" to project.group.toString(), "version" to project.version.toString())
    val out = layout.buildDirectory.file("generated/pom-properties/pom.properties")
    inputs.properties(props)
    outputs.file(out)
    doLast {
        out.get().asFile.writeText(props.entries.joinToString("") { "${it.key}=${it.value}\n" })
    }
}

listOf(tasks.jar, tasks.named<Jar>("sourcesJar")).forEach { jarTask ->
    jarTask.configure {
        from("LICENSE", "NOTICE")
        into("META-INF/maven/${project.group}/${project.name}") {
            from(tasks.named("generatePomFileForMavenPublication")) {
                rename { "pom.xml" }
            }
            from(generatePomProperties)
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.javadoc {
    val title = "Kitteh IRC Client Library ${project.version} API"
    (options as StandardJavadocDocletOptions).apply {
        encoding = "UTF-8"
        docEncoding = "UTF-8"
        charSet = "UTF-8"
        windowTitle(title)
        docTitle(title)
        use(true)
        bottom("Copyright &#169; 2013&#x2013;${Year.now()} <a href=\"https://kitteh.dev\">Kitteh</a>. All rights reserved.")
    }
}

// Every package with classes must be exported by module-info, so a new package can't silently become invisible to modular users.
val verifyModuleExports = tasks.register("verifyModuleExports") {
    val classesDir = sourceSets.main.get().java.classesDirectory
    inputs.dir(classesDir)
    doLast {
        val root = classesDir.get().asFile
        val descriptor = root.resolve("module-info.class").inputStream().use { ModuleDescriptor.read(it) }
        val exported = descriptor.exports().filterNot { it.isQualified }.map { it.source() }.toSet()
        val packages = root.walk()
            .filter { it.isFile && it.extension == "class" && it.name != "module-info.class" && it.name != "package-info.class" }
            .map { it.parentFile.relativeTo(root).invariantSeparatorsPath.replace('/', '.') }
            .toSortedSet()
        val missing = packages - exported
        if (missing.isNotEmpty()) {
            throw GradleException("Packages not exported by module ${descriptor.name()} (add them to src/main/java/module-info.java):\n  " + missing.joinToString("\n  "))
        }
    }
}

tasks.check {
    dependsOn(verifyModuleExports)
}

// Releases must document the version in the README and docs dependency snippets.
val verifyDocVersions = tasks.register("verifyDocVersions") {
    val projectVersion = project.version.toString()
    val docs = listOf("README.md", "docs/index.md").map { layout.projectDirectory.file(it) }
    inputs.property("version", projectVersion)
    inputs.files(docs)
    onlyIf { !projectVersion.endsWith("-SNAPSHOT") }
    doLast {
        val expected = listOf("<version>$projectVersion</version>", "client-lib:$projectVersion\"")
        val missing = docs.flatMap { doc ->
            val text = doc.asFile.readText()
            expected.filterNot { it in text }.map { "${doc.asFile.name}: $it" }
        }
        if (missing.isNotEmpty()) {
            throw GradleException("Docs don't reference version $projectVersion:\n  " + missing.joinToString("\n  "))
        }
    }
}

tasks.withType<AbstractPublishToMaven>().configureEach {
    dependsOn(verifyDocVersions)
}
