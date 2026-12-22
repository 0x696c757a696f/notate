pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: repo.maven.apache.org rate-limits CI runners (HTTP 429).
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        kotlin("jvm") version "2.2.0"
    }
}
/**
 * Artifacts that only one of the later repositories has: the Onyx SDK and three old libraries it depends on (Boox
 * repository), and dav4jvm of the legacy app (JitPack). Without this Gradle asks every repository above first, and a
 * rate-limited answer (HTTP 429) from Maven Central fails the build instead of moving on.
 */
fun org.gradle.api.artifacts.repositories.ArtifactRepository.elsewhereOnly() = content {
    excludeGroupByRegex("com\\.onyx\\..*")
    excludeGroup("com.jakewharton.hugo.fix")
    excludeVersion("pub.devrel", "easypermissions", "0.2.1")
    excludeVersion("com.tencent", "mmkv", "1.0.19")
    excludeGroup("com.github.bitfireAT")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google { elsewhereOnly() }
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            elsewhereOnly()
        }
        mavenCentral { elsewhereOnly() }
        maven {
            url = uri("https://jitpack.io")
            content {
                excludeGroupByRegex("com\\.onyx\\..*")
                excludeGroup("com.jakewharton.hugo.fix")
                excludeVersion("pub.devrel", "easypermissions", "0.2.1")
                excludeVersion("com.tencent", "mmkv", "1.0.19")
            }
        }
        maven {
            url = uri("http://repo.boox.com/repository/maven-public/")
            isAllowInsecureProtocol = true
        }
    }
}
rootProject.name = "Notate"
include(":app")
include(":ocr-runtime")

// Notate Next (rewrite, see plans/rewrite): pure-JVM core as an included build + Android shells.
includeBuild("next/core")
include(
    ":next:platform", ":next:render", ":next:editor", ":next:pdf", ":next:web",
    ":next:export", ":next:search", ":next:library", ":next:app",
)
listOf("platform", "render", "editor", "pdf", "web", "export", "search", "library", "app").forEach {
    project(":next:$it").projectDir = file("next/android/$it")
}
