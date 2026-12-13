plugins { java }

group = "dev.spawnjoin"
version = providers.gradleProperty("pluginVersion").getOrElse("1.0.2")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories { maven("https://repo.papermc.io/repository/maven-public/") }

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.135-stable")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand(mapOf("version" to project.version.toString()))
    }
}
