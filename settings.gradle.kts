import java.util.Properties

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Dosana"

include(":app")

// El proyecto vive en OneDrive: las salidas de build van a una carpeta local
// (clave dosana.buildRoot en local.properties) para que OneDrive no las sincronice.
val localProperties =
    Properties().apply {
        val file = settingsDir.resolve("local.properties")
        if (file.exists()) file.inputStream().use(::load)
    }
localProperties.getProperty("dosana.buildRoot")?.let { buildRoot ->
    gradle.beforeProject {
        val relative = if (path == ":") "root" else path.removePrefix(":").replace(':', '/')
        layout.buildDirectory.set(File(buildRoot, relative))
    }
}
