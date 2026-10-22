plugins {
    id("dev.isxander.modstitch.base") version "0.8.5"
    id("me.modmuss50.mod-publish-plugin") version "2.1.1"
}

val modId = property("mod.id").toString()
val mcVersion = property("deps.minecraft").toString()
val targetNeoForgeVersion = property("deps.neoforge").toString()
val jeiVersion = property("deps.jei").toString()
val curiosVersion = property("deps.curios").toString()
val artifactVersion = "${property("mod.version")}+$mcVersion"
val javaVersion = 21

group = property("mod.group").toString()
version = artifactVersion
base.archivesName = "$modId-neoforge"

modstitch {
    minecraftVersion = mcVersion
    moddevgradle {
        neoForgeVersion = targetNeoForgeVersion
        defaultRuns()
    }
}

repositories {
    // Modstitch provides an exclusive Cursemaven repository for curse.maven.
    exclusiveContent {
        forRepository { maven("https://maven.theillusivec4.top/") }
        filter { includeGroup("top.theillusivec4.curios") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.blamejared.com/") }
        filter {
            includeGroup("mezz.jei")
            includeGroup("net.mezzdev.config")
        }
    }
    mavenCentral()
    maven("https://maven.neoforged.net/releases/")
    maven("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/")
    maven("https://api.modrinth.com/maven")
}

dependencies {
    // Official Configured: native config screens, separate client mod jar.
    runtimeOnly("curse.maven:configured-457570:7276577") { isTransitive = false }
    implementation("software.bernie.geckolib:geckolib-neoforge-1.21.1:4.9.2")
    implementation("maven.modrinth:attributefix:21.1.3")
    compileOnly("top.theillusivec4.curios:curios-neoforge:$curiosVersion:api")
    runtimeOnly("top.theillusivec4.curios:curios-neoforge:$curiosVersion")
    compileOnly("mezz.jei:jei-$mcVersion-neoforge-api:$jeiVersion")
    // The full JEI mod already contains its internal modules and API classes.
    runtimeOnly("mezz.jei:jei-$mcVersion-neoforge:$jeiVersion") { isTransitive = false }
    runtimeOnly("maven.modrinth:uy4Cnpcm:1sdJl7J1")
    runtimeOnly("maven.modrinth:aaRl8GiW:EE1FHDyD")
}

tasks {
    processResources {
        dependsOn("stonecutterGenerate")
        val props = mapOf(
            "id" to project.property("mod.id"),
            "name" to project.property("mod.name"),
            "version" to project.property("mod.version"),
            "authors" to project.property("mod.authors"),
            "description" to project.property("mod.description"),
            "license" to project.property("mod.license"),
            "packFormat" to project.property("vers.packFormat"),
            "loaderVersion" to project.property("vers.loaderRange"),
            "minecraftVersionRange" to project.property("vers.minecraftRange"),
            "neoForgeVersionRange" to project.property("vers.neoForgeRange"),
        )
        inputs.properties(props)
        filesMatching("META-INF/neoforge.mods.toml") {
            expand(props)
        }
        filesMatching("pack.mcmeta") {
            expand(props)
        }
        exclude("META-INF/mods.toml")
        exclude("data/*/structures/**")
        exclude("data/*/recipes/**")
        exclude("data/**/loot_tables/**")
        exclude("data/**/tags/blocks/**")
        exclude("data/**/tags/entity_types/**")
        exclude("data/**/tags/items/**")
    }

    withType<JavaCompile>().configureEach {
        dependsOn("stonecutterGenerate")
        options.encoding = "UTF-8"
        options.release.set(javaVersion)
    }

    withType<Jar>().configureEach {
        archiveVersion.set(artifactVersion)
    }
}

java {
    withSourcesJar()
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
}

apply(from = rootProject.file("gradle/compact-animations.gradle"))
apply(from = rootProject.file("gradle/lazy-effects.gradle"))
apply(from = rootProject.file("gradle/optimized-textures.gradle"))
apply(from = rootProject.file("gradle/curseforge.gradle"))
