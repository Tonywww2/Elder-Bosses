plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1-forge"

stonecutter parameters {
    val loader = current.project.substringAfterLast('-')
    constants {
        match(loader, "forge", "neoforge")
    }
}

val releaseBuilds = stonecutter.tasks.named("build").map { it.values }

tasks.register("publishAllVersions") {
    group = "publishing"
    description = "Builds both default mod JARs and publishes them to CurseForge."
    dependsOn(releaseBuilds)
    dependsOn(stonecutter.tasks.named("publishMods").map { it.values })
}

// Finish every scheduled build before the first upload, including direct Gradle use.
subprojects {
    tasks.matching { it.name == "publishCurseforge" }.configureEach {
        mustRunAfter(releaseBuilds)
    }
}
stonecutter.tasks.order("publishCurseforge")
