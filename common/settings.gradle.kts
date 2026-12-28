//
// © 2024-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
//

pluginManagement {
    // Make convention plugins from build-logic available during plugin resolution
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

/** Loads the properties file at [path], relative to this directory. Returns no properties if it doesn't exist. */
fun loadProperties(path: String) =
    java.util.Properties().also { props ->
        rootDir
            .resolve(path)
            .takeIf { it.exists() }
            ?.inputStream()
            ?.use { props.load(it) }
    }

val buildProperties = loadProperties("config/build.properties")

// Paths on this machine. common/local.properties is the earlier location: it still works, but
// config/local.properties takes precedence for the properties that both files set.
val configLocalProperties = loadProperties("config/local.properties")
val localProperties = loadProperties("local.properties").apply { putAll(configLocalProperties) }

if (configLocalProperties.containsKey("sdk.dir")) {
    logger.warn(
        "WARNING: sdk.dir in common/config/local.properties has no effect, because the Android Gradle plugin " +
            "doesn't read that file. Set it in common/local.properties, or set ANDROID_HOME.",
    )
}

gradle.extra["libDir"] = localProperties.getProperty("lib.dir")
    ?: "$rootDir/../android/libs"

gradle.extra["godotDir"] = localProperties.getProperty("godot.dir")
    ?: "$rootDir/../ios/godot"

// Cache directory for the Godot editor used by the headless integration tests
gradle.extra["godotEditorDir"] = localProperties.getProperty("godot.editor.dir")
    ?: "$rootDir/../addon/godot-editor"

// Cache directory for the GMP Menu release archives bundled into the addon
gradle.extra["gmpMenuDir"] = localProperties.getProperty("gmp.menu.dir")
    ?: "$rootDir/../addon/gmp-menu"

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()

        ivy {
            name = "Node.js"
            url = uri("https://nodejs.org/dist")
            patternLayout {
                artifact("v[revision]/[artifact]-v[revision]-[classifier].[ext]")
            }
            metadataSources {
                artifact()
            }
            content {
                includeGroup("org.nodejs")
            }
        }

        flatDir {
            dirs(gradle.extra["libDir"] as String)
        }
    }
}

rootProject.name = buildProperties.getProperty("gradleProjectName", "godot-plugin")
include(":addon")
include(":android")
include(":ios")

project(":addon").apply {
    projectDir = file("$rootDir/../addon")
    buildFileName = "addon-build.gradle.kts"
}

project(":android").apply {
    projectDir = file("$rootDir/../android")
    buildFileName = "android-build.gradle.kts"
}

project(":ios").apply {
    projectDir = file("$rootDir/../ios")
    buildFileName = "ios-build.gradle.kts"
}
