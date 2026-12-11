import java.io.File
import java.util.Properties

pluginManagement {
    repositories {
        google()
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

rootProject.name = "Ventus"
include(":app")
include(":ui")
include(":wear")

fun properties(file: File) = Properties().apply { if (file.exists()) file.inputStream().use(::load) }

fun git(directory: File, vararg args: String): String {
    val process = ProcessBuilder("git", *args).directory(directory).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText().trim()
    check(process.waitFor() == 0) { "git ${args.joinToString(" ")} failed: $output" }
    return output
}

fun checkout(repo: String): File {
    properties(file("local.properties")).getProperty("$repo.dir")?.let { return file(it) }
    val ref = properties(file("dependencies.properties")).getProperty(repo) ?: error("No version of $repo in dependencies.properties")
    val dir = file(".deps/$repo")
    if (!dir.resolve(".git").exists()) {
        dir.mkdirs()
        git(dir, "init", "--quiet")
        git(dir, "remote", "add", "origin", "https://github.com/forescoop/$repo.git")
    }
    val stamp = dir.resolve(".git/ventus-ref")
    if (!stamp.exists() || stamp.readText() != ref) {
        git(dir, "-c", "http.lowSpeedLimit=1000", "-c", "http.lowSpeedTime=60", "fetch", "--quiet", "--depth", "1", "origin", ref)
        git(dir, "checkout", "--quiet", "--force", "FETCH_HEAD")
        stamp.writeText(ref)
    }
    properties(file("local.properties")).getProperty("sdk.dir")?.let { sdk ->
        dir.resolve("android/local.properties").writeText("sdk.dir=$sdk\n")
    }
    return dir
}

val local = properties(file("local.properties"))
val windguru = local.getProperty("ventus-windguru.dir") != null || local.getProperty("ventus.windguru") == "true"

(listOf("ventus-core", "ventus-openmeteo") + listOfNotNull("ventus-windguru".takeIf { windguru })).forEach { repo ->
    includeBuild(checkout(repo).resolve("android")) { name = repo }
}
