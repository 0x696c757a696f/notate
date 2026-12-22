// Google's mirror of Maven Central first: repo.maven.apache.org rate-limits CI runners (HTTP 429).
val centralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"
pluginManagement { repositories { maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }; gradlePluginPortal(); mavenCentral() } }
dependencyResolutionManagement {
    repositories { maven { url = uri(centralMirror) }; mavenCentral() } // no google(): unreachable from cloud sessions
}
rootProject.name = "notate-core"
include(":geometry", ":model", ":store", ":ink", ":doc", ":input", ":workspace", ":web", ":search", ":legacy", ":testing")
