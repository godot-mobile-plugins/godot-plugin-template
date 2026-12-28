//
// © 2026-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
//

import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.FileSystemOperations
import org.gradle.process.ExecOperations
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject

plugins {
    id("base-conventions")
    alias(libs.plugins.undercouch.download)
}

// -- Load config data classes --------------------------------------------------
//
// pluginDir, repositoryRootDir, archiveDir, demoDir, pluginArchiveiOS and all
// other shared extras are already set on project.extra by base-conventions.
// The typed data classes give cast-free, IDE-navigable access to all values.
// iosConfig replaces every manual ios.properties read that previously appeared
// inside doFirst / outputs.upToDateWhen blocks throughout this file.

val pluginConfig = loadPluginConfig()
val godotConfig = loadGodotConfig()
val iosConfig = loadIosConfig()

// -- Injected services interface -----------------------------------------------

interface Injected {
    @get:Inject
    val execOps: ExecOperations

    @get:Inject
    val fsOps: FileSystemOperations

    @get:Inject
    val archiveOps: ArchiveOperations
}

val derivedDataDir = file("$projectDir/build/DerivedData")

// -- Test-report helper functions ---------------------------------------------
//
// Reading results is iOS-specific and lives here. The SuiteResult/CoverageRow
// types, the TEST RESULTS / CODE COVERAGE printers and failBuildIfTestsFailed()
// are shared with Android in build-logic (TestReporting.kt).

/**
 * Parses per-suite test results from an xcresult bundle by running
 * `xcrun xcresulttool get test-results tests`. Recursively walks the test-node
 * tree to locate every "Test Suite" node and tallies its direct "Test Case"
 * children by result. Returns an empty list when the command fails or produces
 * no usable output.
 */
fun parseIosSuiteResults(
    execOps: ExecOperations,
    bundlePath: String,
): List<SuiteResult> {
    val out = java.io.ByteArrayOutputStream()
    val execResult =
        execOps.exec {
            commandLine(
                "xcrun",
                "xcresulttool",
                "get",
                "test-results",
                "tests",
                "--path",
                bundlePath,
                "--format",
                "json",
            )
            standardOutput = out
            errorOutput = java.io.ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
    if (execResult.exitValue != 0) return emptyList()

    return runCatching {
        @Suppress("UNCHECKED_CAST")
        val root =
            groovy.json
                .JsonSlurper()
                .parseText(out.toString("UTF-8")) as Map<String, Any>

        @Suppress("UNCHECKED_CAST")
        val testNodes = root["testNodes"] as? List<Map<String, Any>> ?: return emptyList()

        val suites = mutableListOf<SuiteResult>()

        fun walk(nodes: List<Map<String, Any>>) {
            for (node in nodes) {
                val nodeType = node["nodeType"] as? String ?: ""

                @Suppress("UNCHECKED_CAST")
                val children = node["children"] as? List<Map<String, Any>> ?: emptyList()

                if (nodeType == "Test Suite") {
                    val testCases = children.filter { (it["nodeType"] as? String) == "Test Case" }
                    if (testCases.isNotEmpty()) {
                        // Strip package prefix to match the Android substringAfterLast('.') convention.
                        val suiteName = (node["name"] as? String ?: "Unknown").substringAfterLast('.')
                        var passed = 0
                        var failed = 0
                        var skipped = 0
                        testCases.forEach { tc ->
                            when ((tc["result"] as? String)?.lowercase()) {
                                "passed" -> passed++

                                "failed" -> failed++

                                // xcresulttool uses "skipped" and "expected failure"
                                "skipped", "expected failure" -> skipped++

                                else -> passed++
                            }
                        }
                        suites.add(
                            SuiteResult(
                                suiteName,
                                passed + failed + skipped,
                                passed,
                                failed,
                                skipped,
                            ),
                        )
                    }
                }

                if (children.isNotEmpty()) walk(children)
            }
        }

        walk(testNodes)
        suites.sortedBy { it.name }
    }.getOrDefault(emptyList())
}

/** Returns the number of failed tests in [resultBundle], or 0 when there is no bundle. */
fun countFailedIosTests(
    execOps: ExecOperations,
    resultBundle: File,
): Int =
    if (resultBundle.exists()) {
        parseIosSuiteResults(execOps, resultBundle.absolutePath).sumOf { it.failed }
    } else {
        0
    }

/**
 * Parses line-coverage data from an xcresult bundle using
 * `xcrun xccov view --report --json`. Returns one [CoverageRow] per
 * non-framework build target, sorted alphabetically. Returns an empty list
 * when coverage data is unavailable (e.g. `-enableCodeCoverage YES` was not
 * passed to xcodebuild).
 */
fun parseIosCoverage(
    execOps: ExecOperations,
    bundlePath: String,
): List<CoverageRow> {
    val out = java.io.ByteArrayOutputStream()
    val execResult =
        execOps.exec {
            commandLine("xcrun", "xccov", "view", "--report", "--json", bundlePath)
            standardOutput = out
            errorOutput = java.io.ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
    if (execResult.exitValue != 0) return emptyList()

    return runCatching {
        @Suppress("UNCHECKED_CAST")
        val root =
            groovy.json
                .JsonSlurper()
                .parseText(out.toString("UTF-8")) as Map<String, Any>

        @Suppress("UNCHECKED_CAST")
        val targets = root["targets"] as? List<Map<String, Any>> ?: return emptyList()

        targets
            .mapNotNull { t ->
                val name = t["name"] as? String ?: return@mapNotNull null
                // Exclude precompiled Apple system frameworks — they carry no project source coverage.
                if (name.endsWith(".framework")) return@mapNotNull null
                val covered = (t["coveredLines"] as? Number)?.toLong() ?: 0L
                val total = (t["executableLines"] as? Number)?.toLong() ?: 0L
                CoverageRow(name, covered, total)
            }.sortedBy { it.name }
    }.getOrDefault(emptyList())
}

// -- Simulator selection -------------------------------------------------------

val simulatorBootTimeoutSeconds = 120L

/**
 * Finds the simulator to run the tests on in the output of `simctl list devices available -j`.
 *
 * @param platform  `test_platform`, e.g. "iOS Simulator"
 * @param name      `test_destination_name`, e.g. "iPhone 17"
 * @param os        `test_os`: "latest" for the newest runtime that has the device, or a version.
 *                  "26" matches the newest 26.x runtime. Patch versions are ignored, because
 *                  simctl's runtime identifiers don't include them.
 * @return the UDID and OS version of the simulator, or null when none matches
 */
fun findSimulator(
    devicesJson: String,
    platform: String,
    name: String,
    os: String,
): Pair<String, String>? {
    @Suppress("UNCHECKED_CAST")
    val parsed = groovy.json.JsonSlurper().parseText(devicesJson) as Map<String, Any>

    @Suppress("UNCHECKED_CAST")
    val devicesByRuntime = parsed["devices"] as Map<String, List<Map<String, Any>>>

    // Runtime identifiers look like com.apple.CoreSimulator.SimRuntime.iOS-26-5
    val runtimePrefix = "com.apple.CoreSimulator.SimRuntime.${platform.removeSuffix(" Simulator")}-"
    val requestedVersion = if (os == "latest") emptyList() else os.split(".").take(2).map { it.toIntOrNull() }

    return devicesByRuntime
        .filterKeys { it.startsWith(runtimePrefix) }
        .map { (runtime, devices) ->
            runtime.removePrefix(runtimePrefix).split("-").map { it.toIntOrNull() ?: 0 } to devices
        }.filter { (version, _) -> version.take(requestedVersion.size) == requestedVersion }
        .sortedWith(
            compareByDescending<Pair<List<Int>, List<Map<String, Any>>>> { (version, _) -> version[0] }
                .thenByDescending { (version, _) -> version.getOrElse(1) { 0 } },
        ).firstNotNullOfOrNull { (version, devices) ->
            devices
                .firstOrNull { it["name"] == name && it["isAvailable"] == true }
                ?.let { it["udid"] as String to version.joinToString(".") }
        }
}

// -- Helpers -------------------------------------------------------------------

fun buildTimestamp(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))

// -- iOS library archives ------------------------------------------------------

/** File in each xcarchive with the [iosSourceFingerprint] of the sources it was built from. */
val sourceFingerprintFile = "source-fingerprint.txt"

/** The shared configuration, without the paths on this machine, which don't change what is built. */
val commonConfigFiles = fileTree("$rootDir/config") { exclude("local.properties") }

/** The files that determine what is in the plugin's iOS library. All are inputs of the build tasks. */
val iosLibrarySources =
    files(
        fileTree("$projectDir/src") { exclude("test/**") },
        fileTree("$projectDir/config"),
        commonConfigFiles,
    )

/** Returns a hash of the paths and content of [iosLibrarySources]. */
fun iosSourceFingerprint(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    iosLibrarySources.files
        .map { it.relativeTo(rootDir.parentFile).invariantSeparatorsPath to it }
        .sortedBy { (path, _) -> path }
        .forEach { (path, file) ->
            digest.update("$path\n${file.length()}\n".toByteArray())
            digest.update(file.readBytes())
        }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Deletes every object from the static library [lib] that doesn't belong to the plugin's own
 * sources, such as the objects of SPM packages. [lib] must contain a single architecture.
 */
fun stripSpmObjects(
    execOps: ExecOperations,
    lib: File,
) {
    val listOutput = java.io.ByteArrayOutputStream()
    execOps.exec {
        commandLine("xcrun", "ar", "-t", lib.absolutePath)
        standardOutput = listOutput
    }

    // `ar -t` gives one bare filename per line, e.g. "FirebaseAuth.o"
    val allObjects: List<String> =
        listOutput
            .toString("UTF-8")
            .lines()
            .map { it.trim() }
            .filter { it.endsWith(".o") }

    // Build the set of object names that belong to the plugin's own sources.
    // Each source file compiles to <name>.o in the archive.
    val pluginSrcDir = file("$projectDir/src")
    val pluginObjectNames: Set<String> =
        fileTree(pluginSrcDir) {
            include("**/*.mm", "**/*.m", "**/*.swift", "**/*.cpp")
        }.files.map { it.nameWithoutExtension + ".o" }.toSet()

    // In Release (WMO) builds Xcode merges all Swift sources into a single
    // object named <scheme>.o. Preserve it unconditionally.
    val wmoObjectName = "${pluginConfig.pluginModuleName}_plugin.o"

    // Everything not produced by the plugin's own source files is a foreign
    // SPM dependency that must be stripped.
    val objectsToStrip: List<String> =
        allObjects.filter { obj ->
            obj !in pluginObjectNames && obj != wmoObjectName
        }

    if (objectsToStrip.isEmpty()) {
        println("No SPM dependency objects found — archive is already clean.")
    } else {
        println("Stripping ${objectsToStrip.size} SPM object(s) from ${lib.name}:")
        var strippedCount = 0
        var failedObjects = mutableListOf<String>()

        // macOS ar -d requires one member per invocation.
        objectsToStrip.forEach { obj ->
            val result =
                execOps.exec {
                    commandLine("xcrun", "ar", "-d", lib.absolutePath, obj)
                    isIgnoreExitValue = true
                }
            if (result.exitValue == 0) {
                println("  Stripped: $obj")
                strippedCount++
            } else {
                // Member may be absent in some build variants — not fatal.
                logger.debug("  $obj not present in ${lib.name} (skipped)")
                failedObjects.add(obj)
            }
        }

        if (failedObjects.isNotEmpty()) {
            logger.warn(
                "Warning: {} object(s) could not be stripped: {}. " +
                    "Verify with: xcrun ar -t {}",
                failedObjects.size,
                failedObjects,
                lib.absolutePath,
            )
        }
        println("Stripped $strippedCount/${objectsToStrip.size} SPM object(s) from ${lib.name}")
    }
}

/**
 * Registers one of the four iOS build variants. Runs xcodebuild archive directly
 * without delegating back to build_ios.sh.
 *
 * [iosConfig] is captured from the enclosing build script scope and used in
 * place of every manual ios.properties read that previously appeared inside
 * the doFirst block.
 *
 * @param name             task name, e.g. "buildiOSDebug"
 * @param description      human-readable description
 * @param sdk              xcodebuild -sdk value: "iphoneos" or "iphonesimulator"
 * @param archiveName      base name of the xcarchive, e.g. "ios_debug"
 * @param derivedDataName  subdirectory under DerivedData, e.g. "ios_debug"
 * @param isDebug          true -> adds GCC_PREPROCESSOR_DEFINITIONS with DEBUG_ENABLED=1
 */
fun TaskContainerScope.registerIosBuildTask(
    name: String,
    description: String,
    sdk: String,
    archiveName: String,
    derivedDataName: String,
    isDebug: Boolean,
) {
    val godotDir: String by project.gradle.extra

    val scheme = "${pluginConfig.pluginModuleName}_plugin"
    val workspace = file("$projectDir/plugin.xcodeproj/project.xcworkspace")
    val libDir = file("$projectDir/build/lib")
    val archiveDir = libDir.resolve("$archiveName.xcarchive")

    val execOps = project.objects.newInstance<Injected>().execOps
    register<Exec>(name) {
        this.description = description
        group = "build"

        dependsOn(
            "validateSwiftVersion",
            "syncSwiftVersionToPbxproj",
            "validatePlatformVersion",
            "syncPlatformVersionToPbxproj",
            "validateGodotVersion",
            project(":addon").tasks.named("generateGDScript"),
            project(":addon").tasks.named("generateiOSConfig"),
            project(":addon").tasks.named("copyAssets"),
            "updateSPMDependencies",
            "resolveSPMDependencies",
            "downloadGodotHeaders",
        )

        inputs.files(project(":addon").tasks.named("generateGDScript").map { it.outputs.files })
        inputs.files(project(":addon").tasks.named("generateiOSConfig").map { it.outputs.files })
        inputs.files(project(":addon").tasks.named("copyAssets").map { it.outputs.files })
        inputs.dir("$projectDir/src")
        inputs.files(commonConfigFiles)
        inputs.files(fileTree("$projectDir/config"))
        // Track swift_version and platform_version as build inputs - if either changes the task re-runs
        inputs.property("swiftVersion", iosConfig.swiftVersion)
        inputs.property("platformVersion", iosConfig.platformVersion)

        outputs.dir(archiveDir)

        finalizedBy("copyiOSBuildArtifacts")

        var sourceFingerprint = ""

        doFirst {
            if (iosConfig.swiftVersion.isBlank()) {
                throw GradleException(
                    "ERROR: 'swift_version' is not configured in ios/config/ios.properties.\n" +
                        "Please add it before building, e.g.:\n    swift_version=5.9",
                )
            }
            if (iosConfig.platformVersion.isBlank()) {
                throw GradleException(
                    "ERROR: 'platform_version' is not configured in ios/config/ios.properties.\n" +
                        "Please add it before building, e.g.:\n    platform_version=15.0",
                )
            }

            libDir.mkdirs()

            // Written again once the build has succeeded, so a failed build has no fingerprint
            archiveDir.resolve(sourceFingerprintFile).delete()
            sourceFingerprint = iosSourceFingerprint()

            commandLine(
                buildList {
                    add("xcodebuild")
                    add("archive")
                    addAll(listOf("-workspace", workspace.absolutePath))
                    addAll(listOf("-scheme", scheme))
                    addAll(listOf("-archivePath", archiveDir.absolutePath))
                    addAll(listOf("-derivedDataPath", derivedDataDir.resolve(derivedDataName).absolutePath))
                    addAll(listOf("-sdk", sdk))
                    add("SKIP_INSTALL=NO")
                    if (isDebug) add("GCC_PREPROCESSOR_DEFINITIONS=\$(inherited) DEBUG_ENABLED=1")
                    add("GODOT_DIR=$godotDir")
                    add("SWIFT_VERSION=${iosConfig.swiftVersion}")
                    add("IPHONEOS_DEPLOYMENT_TARGET=${iosConfig.platformVersion}")
                },
            )
        }

        doLast {
            val archiveLib = archiveDir.resolve("Products/usr/local/lib")
            val builtLib = archiveLib.resolve("lib$scheme.a")
            val renamedLib = archiveLib.resolve("${pluginConfig.pluginName}.a")

            if (!builtLib.exists()) {
                throw GradleException("Expected build artifact not found: ${builtLib.absolutePath}")
            }
            if (!builtLib.renameTo(renamedLib)) {
                throw GradleException(
                    "Failed to rename ${builtLib.absolutePath} to ${renamedLib.absolutePath}",
                )
            }

            // -- Dynamically strip SPM dependency objects from the static library --
            //
            // xcodebuild archives every compiled SPM package object into the .a via
            // libtool, even when --no-link is used (that only prevents Frameworks-phase
            // linking). We enumerate the .a members with `ar -t`, identify the ones
            // that belong to Firebase / SPM packages (i.e. anything NOT in the plugin's
            // own src/ directory), and delete them one-by-one with `ar -d`.
            //
            // macOS `ar -t` prints one member name per line with no path prefix.
            // macOS `ar -d` accepts exactly one member name per invocation — passing
            // multiple names in a single call silently processes only the first.
            // `ar` can't read libraries with several architectures, which simulator builds
            // produce. Those are split with lipo, stripped, and combined again.
            println("Inspecting archive for SPM dependency objects to strip...")

            val archsOutput = java.io.ByteArrayOutputStream()
            execOps.exec {
                commandLine("xcrun", "lipo", "-archs", renamedLib.absolutePath)
                standardOutput = archsOutput
            }
            val archs = archsOutput.toString("UTF-8").trim().split(" ")

            if (archs.size == 1) {
                stripSpmObjects(execOps, renamedLib)
            } else {
                val thinLibs =
                    archs.map { arch ->
                        val thinLib = temporaryDir.resolve("$arch/${renamedLib.name}")
                        thinLib.parentFile.mkdirs()
                        execOps.exec {
                            commandLine(
                                listOf("xcrun", "lipo", renamedLib.absolutePath, "-thin", arch) +
                                    listOf("-output", thinLib.absolutePath),
                            )
                        }
                        println("Architecture $arch:")
                        stripSpmObjects(execOps, thinLib)
                        thinLib
                    }
                execOps.exec {
                    commandLine(
                        listOf("xcrun", "lipo", "-create") +
                            thinLibs.map { it.absolutePath } +
                            listOf("-output", renamedLib.absolutePath),
                    )
                }
            }

            archiveDir.resolve(sourceFingerprintFile).writeText(sourceFingerprint)
            println("iOS build completed at: ${buildTimestamp()}")
        }
    }
}

/**
 * Registers an xcodebuild-test task that runs the iOS unit-test scheme on an
 * iOS Simulator.
 *
 * @param name         task name, e.g. "testiOS"
 * @param description  human-readable description
 * @param scheme       xcodebuild -scheme value, e.g. "${pluginModuleName}_plugin_tests"
 * @param destination  xcodebuild -destination value, e.g. "platform=iOS Simulator,name=iPhone 17"
 */
fun TaskContainerScope.registerIosTestTask(
    name: String,
    description: String,
    scheme: String,
    destination: String,
) {
    register<Exec>(name) {
        this.description = description
        group = "verification"
        // xcodebuild exits non-zero when tests fail; suppress the raw process
        // error so printTestSummaryiOS can display the formatted table first
        // and then throw a GradleException with a meaningful message —
        // mirroring the ignoreFailures = true pattern used in the Android build.
        // A non-zero exit without failing tests fails this task instead (see doLast).
        isIgnoreExitValue = true

        dependsOn(
            "downloadGodotHeaders",
            "downloadGodotiOSLibrary",
            "validateGodotVersion",
            "validateSwiftVersion",
            "syncSwiftVersionToPbxproj",
            "validatePlatformVersion",
            "syncPlatformVersionToPbxproj",
            "resolveSPMDependencies",
            "bootiOSSimulator",
        )

        val godotDir: String by gradle.extra
        val workspace = file("$projectDir/plugin.xcodeproj/project.xcworkspace")
        val testResultsDir = file("$projectDir/build/TestResults")
        val resultBundle = testResultsDir.resolve("$name.xcresult")
        val execOps = project.objects.newInstance<Injected>().execOps

        inputs.dir("$projectDir/src/main")
        inputs.dir("$projectDir/src/test")
        outputs.dir(testResultsDir)
        // This task succeeds when tests fail (see isIgnoreExitValue above). Without this check, the
        // next run would skip the tests and report the old failures again, even if they came from
        // an interrupted run.
        outputs.upToDateWhen { countFailedIosTests(execOps, resultBundle) == 0 }

        onlyIf("iOS test scheme exists") {
            workspace.exists()
        }

        val extraProps = project.extra

        doFirst {
            // Delete the existing result bundle to avoid xcodebuild errors
            if (resultBundle.exists()) {
                resultBundle.deleteRecursively()
            }

            testResultsDir.mkdirs()

            // Try pulling from Gradle extra properties first (set by bootiOSSimulator), then fallback to env
            val simulatorUdid =
                if (extraProps.has("SIMULATOR_UDID")) {
                    extraProps["SIMULATOR_UDID"] as String
                } else {
                    System.getenv("SIMULATOR_UDID")?.takeIf { it.isNotBlank() }
                }

            val resolvedDestination =
                if (simulatorUdid != null) {
                    logger.lifecycle("testiOS: using SIMULATOR_UDID destination: id:{}", simulatorUdid)
                    "id=$simulatorUdid"
                } else {
                    logger.lifecycle("testiOS: local mode - using configured destination: {}", destination)
                    destination
                }

            commandLine(
                "xcodebuild",
                "test",
                "-workspace",
                workspace.absolutePath,
                "-scheme",
                scheme,
                "-destination",
                resolvedDestination,
                "-derivedDataPath",
                derivedDataDir.absolutePath,
                "-resultBundlePath",
                resultBundle.absolutePath,
                "-enableCodeCoverage",
                "YES",
                "GODOT_DIR=$godotDir",
                "SWIFT_VERSION=${iosConfig.swiftVersion}",
                "IPHONEOS_DEPLOYMENT_TARGET=${iosConfig.platformVersion}",
            )

            // Set a timeout to prevent infinite hangs (30 minutes)
            timeout = java.time.Duration.ofMinutes(30)
        }

        doLast {
            // When xcodebuild fails but no test failed (a build or link error, for example),
            // printTestSummaryiOS has no failure to report. Fail here, so the build doesn't end
            // with BUILD SUCCESSFUL and the next run doesn't skip this task as UP-TO-DATE.
            val exitValue = executionResult.get().exitValue
            if (exitValue != 0 && countFailedIosTests(execOps, resultBundle) == 0) {
                throw GradleException(
                    "xcodebuild test exited with code $exitValue, but no test failed. " +
                        "See the xcodebuild output above for the error.",
                )
            }
        }

        finalizedBy("printTestSummaryiOS")
    }
}

/**
 * Registers a clang-format check or format task for ObjC/C++ sources.
 *
 * @param name        task name
 * @param description human-readable description
 * @param dryRun      true -> --dry-run --Werror, false -> -i (in-place)
 */
fun TaskContainerScope.registerObjCFormatTask(
    name: String,
    description: String,
    dryRun: Boolean,
) {
    val iosSrcDir = file("$projectDir/src")

    register<Exec>(name) {
        this.description = description
        this.group = if (dryRun) "verification" else "formatting"

        workingDir = iosSrcDir

        doFirst {
            val sourceFiles =
                fileTree(iosSrcDir) { include("**/*.mm", "**/*.m", "**/*.h") }
                    .files
                    .map { it.relativeTo(iosSrcDir).path }
                    .sorted()

            if (sourceFiles.isEmpty()) {
                throw GradleException("$name: no source files found under ${iosSrcDir.absolutePath}")
            }

            commandLine(
                buildList {
                    add("clang-format")
                    add("--style=file:../../.github/config/.clang-format")
                    if (dryRun) {
                        add("--dry-run")
                        add("--Werror")
                    } else {
                        add("-i")
                    }
                    addAll(sourceFiles)
                },
            )
        }
    }
}

/**
 * Registers a swiftlint check or fix task for Swift sources.
 *
 * @param name        task name
 * @param description human-readable description
 * @param fix         true -> --fix, false -> lint only
 */
fun TaskContainerScope.registerSwiftFormatTask(
    name: String,
    description: String,
    fix: Boolean,
) {
    register<Exec>(name) {
        this.description = description
        this.group = if (fix) "formatting" else "verification"

        workingDir = projectDir

        doFirst {
            val sourceFiles =
                fileTree(projectDir) {
                    include("**/*.swift")
                    exclude("**/DerivedData/**")
                }.files
                    .map { it.relativeTo(projectDir).path }
                    .sorted()

            if (sourceFiles.isEmpty()) {
                logger.lifecycle("$name: No Swift source files found under ${projectDir.absolutePath}. Skipping.")
                // Provide a dummy command so the Exec task doesn't fail with an empty command line error
                commandLine("echo", "No Swift source files found.")
            } else {
                commandLine(
                    buildList {
                        add("swiftlint")
                        if (fix) add("--fix") else add("lint")
                        add("--config")
                        add("../.github/config/.swiftlint.yml")
                        addAll(sourceFiles)
                    },
                )
            }
        }
    }
}

// -- Tasks ---------------------------------------------------------------------

tasks {
    val pluginDir: String by project.extra
    val repositoryRootDir: String by project.extra
    val archiveDir: String by project.extra
    val demoDir: String by project.extra
    val godotDir: String by gradle.extra

    register<Delete>("removeGodotDirectory") {
        description = "Removes the directory where Godot headers were downloaded"
        group = "setup"

        val godotDirectory = file(godotDir)

        doFirst {
            if (godotDirectory.exists()) {
                logger.lifecycle("Removing '{}' directory...", godotDirectory.absolutePath)
            } else {
                logger.warn("Warning: '{}' directory not found!", godotDirectory.absolutePath)
            }
        }

        delete(godotDirectory)
    }

    register<de.undercouch.gradle.tasks.download.Download>("downloadGodotHeaders") {
        description = "Downloads pre-built Godot headers into the configured directory"
        group = "setup"

        val godotDirectory = file(godotDir)
        val versionFile = godotDirectory.resolve("GODOT_VERSION")
        val expectedVersionString = "${godotConfig.godotVersion}-${godotConfig.godotReleaseType}"
        val filename = "godot-headers-$expectedVersionString.zip"
        val releaseUrl =
            "https://github.com/godot-mobile-plugins/godot-ios-builds/releases/download/" +
                "$expectedVersionString/$filename"
        val archiveFile = file("$godotDir.zip")

        fun headersPresent() = versionFile.exists() && versionFile.readText().trim() == expectedVersionString

        inputs.property("godotVersion", godotConfig.godotVersion)
        inputs.property("godotReleaseType", godotConfig.godotReleaseType)
        inputs.property("godotDir", godotDir)

        // The only declared output is the zip, which doLast deletes, so Gradle can't see the
        // extracted headers. Without this, the task stays UP-TO-DATE after the Godot directory
        // is removed and never downloads it again.
        outputs.upToDateWhen { headersPresent() }

        onlyIf {
            if (headersPresent()) {
                logger.info(
                    "Godot {} already present in {}. Skipping download.",
                    expectedVersionString,
                    godotDirectory.absolutePath,
                )
                return@onlyIf false
            }
            true
        }

        doFirst {
            if (godotDirectory.exists()) {
                if (!versionFile.exists()) {
                    throw GradleException(
                        "ERROR: Godot directory '${godotDirectory.absolutePath}' already exists " +
                            "but contains no GODOT_VERSION file.",
                    )
                }
                val existingVersion = versionFile.readText().trim()
                throw GradleException(
                    "ERROR: Godot directory '${godotDirectory.absolutePath}' already exists but " +
                        "contains version '$existingVersion', which does not match the " +
                        "configured version '$expectedVersionString'. " +
                        "Remove the directory (or run 'removeGodotDirectory') before downloading again, " +
                        "or update 'godotVersion' or 'godotReleaseType' in config/godot.properties.",
                )
            }
        }

        src(releaseUrl)
        dest(archiveFile)
        overwrite(false)
        tempAndMove(true)

        val fsOps = objects.newInstance<Injected>().fsOps
        val archiveOps = objects.newInstance<Injected>().archiveOps

        doLast {
            godotDirectory.mkdirs()

            fsOps.copy {
                from(archiveOps.zipTree(archiveFile))
                includeEmptyDirs = false
                into(godotDirectory)
            }

            archiveFile.delete()
            versionFile.writeText(expectedVersionString)

            println(
                "Godot headers $expectedVersionString successfully " +
                    "downloaded and extracted to ${godotDirectory.absolutePath}",
            )
        }
    }

    register<de.undercouch.gradle.tasks.download.Download>("downloadGodotiOSLibrary") {
        description = "Downloads the Godot iOS Simulator debug static library into the configured Godot directory"
        group = "setup"

        val godotDirectory = file(godotDir)
        val simulatorLib = godotDirectory.resolve("bin/libgodot.ios.template_debug.arm64.simulator.a")
        val archiveFile = godotDirectory.resolve(godotConfig.godotIosSimulatorLibZip)

        // The library goes into the headers' Godot directory. Extracting it first would create
        // that directory without a GODOT_VERSION file, which downloadGodotHeaders rejects.
        dependsOn("downloadGodotHeaders")

        // As in downloadGodotHeaders: the deleted zip is the only declared output, so check the
        // library itself or the task stays UP-TO-DATE after the Godot directory is removed.
        outputs.upToDateWhen { simulatorLib.exists() }

        // Skip when the target library already exists
        onlyIf("Godot iOS Simulator library does not already exist") {
            if (simulatorLib.exists()) {
                logger.lifecycle(
                    "Godot iOS Simulator library already exists at ${simulatorLib.absolutePath}." +
                        " Skipping download.",
                )
                false
            } else {
                true
            }
        }

        inputs.property("godotVersion", godotConfig.godotVersion)
        inputs.property("godotReleaseType", godotConfig.godotReleaseType)
        inputs.property("godotDir", godotDir)

        src(godotConfig.godotIosSimulatorLibUrl)
        dest(archiveFile)
        overwrite(false)
        tempAndMove(true)

        val fsOps = objects.newInstance<Injected>().fsOps
        val archiveOps = objects.newInstance<Injected>().archiveOps

        doLast {
            fsOps.copy {
                from(archiveOps.zipTree(archiveFile))
                includeEmptyDirs = false
                into(godotDirectory)
                // Strip top-level wrapper directory so the result is always
                // $godotDir/bin/libgodot.ios.template_debug.arm64.simulator.a
                eachFile {
                    val segments = relativePath.segments
                    if (segments.size > 1) {
                        relativePath = RelativePath(true, *segments.drop(1).toTypedArray())
                    } else {
                        exclude()
                    }
                }
            }

            if (!simulatorLib.exists()) {
                throw GradleException(
                    "Extraction succeeded but expected library not found: ${simulatorLib.absolutePath}\n" +
                        "Check that the ZIP contains a bin/ directory with the .a file.",
                )
            }

            archiveFile.delete()

            println(
                "Godot iOS Simulator library ${godotConfig.godotVersion}-${godotConfig.godotReleaseType} " +
                    "successfully downloaded and extracted to ${simulatorLib.absolutePath}",
            )
        }
    }

    register("resetSPMDependencies") {
        description = "Removes SPM dependencies from the Xcode project and cleans up all SPM artifacts"
        group = "setup"

        inputs.files(fileTree("$projectDir/config"))

        val execOps = objects.newInstance<Injected>().execOps

        doLast {
            val spmConfigFile = file("$projectDir/config/spm_dependencies.json")
            val deps = readSpmDependencies(spmConfigFile)
            val xcodeproj = "$projectDir/plugin.xcodeproj"
            val scriptDir = file("$repositoryRootDir/script")

            if (deps.isEmpty()) {
                println("Warning: No dependencies found for plugin. Skipping SPM dependency removal.")
            } else {
                println("Removing SPM dependencies from project...")
                val moduleName = "${pluginConfig.pluginModuleName}_plugin"
                val testTargetName = "${pluginConfig.pluginModuleName}_plugin_tests"

                deps.forEach { dep ->
                    dep.products.forEach { product ->
                        // Remove from module target
                        execOps.exec {
                            commandLine(
                                "ruby",
                                "$scriptDir/spm_manager.rb",
                                "-d",
                                "--target",
                                moduleName,
                                xcodeproj,
                                dep.url,
                                dep.version,
                                product,
                            )
                        }
                        // Remove from test target
                        execOps.exec {
                            commandLine(
                                "ruby",
                                "$scriptDir/spm_manager.rb",
                                "-d",
                                "--target",
                                testTargetName,
                                xcodeproj,
                                dep.url,
                                dep.version,
                                product,
                            )
                        }
                    }
                }

                println("Regenerating Package.resolved after dependency removal...")
                execOps.exec {
                    commandLine(
                        "xcodebuild",
                        "-resolvePackageDependencies",
                        "-project",
                        xcodeproj,
                        "-scheme",
                        "${pluginConfig.pluginModuleName}_plugin",
                        "-derivedDataPath",
                        "$projectDir/build/DerivedData",
                    )
                    isIgnoreExitValue = true
                }
            }

            val resolvedFile =
                file("$xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved")
            if (resolvedFile.exists()) {
                println("Removing ${resolvedFile.path} ...")
                resolvedFile.delete()
            }

            val sourcePackagesDir = file("$projectDir/build/DerivedData/SourcePackages")
            if (sourcePackagesDir.exists()) {
                println("Removing SPM cache directory ${sourcePackagesDir.path} ...")
                sourcePackagesDir.deleteRecursively()
            }
        }
    }

    register("updateSPMDependencies") {
        description = "Adds SPM dependencies from $projectDir/config/spm_dependencies.json into the Xcode project"
        group = "setup"

        inputs.files(fileTree("$projectDir/config"))
        outputs.file("$projectDir/plugin.xcodeproj/project.pbxproj")

        finalizedBy("resolveSPMDependencies")

        val execOps = objects.newInstance<Injected>().execOps

        doLast {
            val spmConfigFile = file("$projectDir/config/spm_dependencies.json")
            val deps = readSpmDependencies(spmConfigFile)

            var totalProducts = deps.sumOf { it.products.size }
            println("Found $totalProducts SPM ${if (totalProducts == 1) "dependency" else "dependencies"}:")
            deps.forEach { dep ->
                dep.products.forEach { println("\t• $it (${dep.url} @ ${dep.version})") }
            }
            println()

            val spmTestConfigFile = file("$projectDir/config/spm_test_dependencies.json")
            val testDeps = if (spmTestConfigFile.exists()) readSpmDependencies(spmTestConfigFile) else emptyList()

            // The Xcode project has one package reference, and so one version, per URL
            (deps + testDeps).groupBy({ it.url }, { it.version }).forEach { (url, versions) ->
                if (versions.distinct().size > 1) {
                    throw GradleException(
                        "SPM package '$url' is configured with different versions: " +
                            "${versions.distinct().joinToString()}. Use the same version for every entry in " +
                            "ios/config/spm_dependencies.json and ios/config/spm_test_dependencies.json.",
                    )
                }
            }

            val rubyAvailable =
                execOps
                    .exec {
                        commandLine("which", "ruby")
                        isIgnoreExitValue = true
                    }.exitValue == 0
            if (!rubyAvailable) {
                throw GradleException("Ruby is required to inject SPM dependencies but was not found on PATH.")
            }

            val gemAvailable =
                execOps
                    .exec {
                        commandLine("gem", "list", "-i", "^xcodeproj\$")
                        isIgnoreExitValue = true
                    }.exitValue == 0
            if (!gemAvailable) {
                println("Installing 'xcodeproj' Ruby gem...")
                execOps.exec { commandLine("gem", "install", "xcodeproj", "--user-install") }
            }

            val xcodeproj = "$projectDir/plugin.xcodeproj"
            val scriptDir = file("$repositoryRootDir/script")

            // -- Module target: compile-only (--no-link) ----------------------
            // Dependency frameworks must be in packageProductDependencies so the
            // Swift compiler can resolve their modules (Authentication.swift,
            // AuthProviding.swift etc. import them).  However they must NOT be
            // linked into *Plugin.a — the consuming Godot app links them
            // independently, and duplicate symbols would cause export failure.
            val moduleName = "${pluginConfig.pluginModuleName}_plugin"
            val testTargetName = "${pluginConfig.pluginModuleName}_plugin_tests"

            if (!deps.isEmpty()) {
                println("Updating Xcode project with SPM dependencies...")
                println("  - Module target '$moduleName' (compile-only, not linked):")
                deps.forEach { dep ->
                    dep.products.forEach { product ->
                        println("      • $product")
                        execOps.exec {
                            commandLine(
                                "ruby",
                                "$scriptDir/spm_manager.rb",
                                "-a",
                                "--target",
                                moduleName,
                                "--no-link",
                                xcodeproj,
                                dep.url,
                                dep.version,
                                product,
                            )
                        }
                    }
                }

                println("SPM update completed for main target.")
            } else {
                println("Warning: No dependencies found for plugin. Skipping SPM update for main target.")
            }

            totalProducts = testDeps.sumOf { it.products.size }
            println("Found $totalProducts SPM test ${if (totalProducts == 1) "dependency" else "dependencies"}:")
            testDeps.forEach { dep ->
                dep.products.forEach { println("\t• $it (${dep.url} @ ${dep.version})") }
            }
            println()

            if (!testDeps.isEmpty()) {
                // -- Test target: compile + link (normal) --------------------------
                // The test target compiles Swift files directly (not via the .a) and
                // must link frameworks itself.

                println("  - Test target '$testTargetName' (compile + link):")
                testDeps.forEach { dep ->
                    dep.products.forEach { product ->
                        println("      • $product")
                        execOps.exec {
                            commandLine(
                                "ruby",
                                "$scriptDir/spm_manager.rb",
                                "-a",
                                "--target",
                                testTargetName,
                                xcodeproj,
                                dep.url,
                                dep.version,
                                product,
                            )
                        }
                    }
                }

                println("SPM update completed for test target.")
            } else {
                println("Warning: No test dependencies found for plugin. Skipping SPM update for test target.")
            }
        }
    }

    register("resolveSPMDependencies") {
        description = "Resolves SPM package dependencies via xcodebuild"
        group = "setup"

        mustRunAfter("updateSPMDependencies")

        val xcodeproj = "$projectDir/plugin.xcodeproj"

        // Both files are optional. inputs.file() would fail the build if one of them doesn't exist.
        inputs.files(
            "$projectDir/config/spm_dependencies.json",
            "$projectDir/config/spm_test_dependencies.json",
        )
        inputs.files(fileTree(xcodeproj) { include("**/*.pbxproj", "**/project.pbxproj") })

        outputs.file("$xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved")
        outputs.dir(derivedDataDir.resolve("SourcePackages"))

        val execOps = objects.newInstance<Injected>().execOps

        doLast {
            // Packages are resolved for the whole project, so this includes the test target's
            val result =
                execOps.exec {
                    commandLine(
                        "xcodebuild",
                        "-resolvePackageDependencies",
                        "-project",
                        xcodeproj,
                        "-scheme",
                        "${pluginConfig.pluginModuleName}_plugin",
                        "-derivedDataPath",
                        derivedDataDir.absolutePath,
                        "GODOT_DIR=$godotDir",
                    )
                    isIgnoreExitValue = true
                }
            if (result.exitValue != 0) {
                throw GradleException(
                    "Couldn't resolve the SPM dependencies (xcodebuild exited with code ${result.exitValue}). " +
                        "See the xcodebuild output above for the error.",
                )
            }
        }
    }

    register("validateSwiftVersion") {
        description = "Fails the build with a clear error if swift_version is missing from ios.properties"
        group = "verification"
        // Always re-run: this is a fast guard step whose purpose is to catch
        // misconfiguration before a slow Xcode build starts.
        outputs.upToDateWhen { false }

        // Track the value as an input so Gradle knows when it changes.
        inputs.property("swiftVersion", iosConfig.swiftVersion)

        doLast {
            if (iosConfig.swiftVersion.isBlank()) {
                throw GradleException(
                    "ERROR: 'swift_version' is not configured in ios/config/ios.properties.\n" +
                        "Please add it before building, e.g.:\n    swift_version=5.9",
                )
            }
        }
    }

    register("validatePlatformVersion") {
        description = "Fails the build with a clear error if platform_version is missing from ios.properties"
        group = "verification"
        // Always re-run: this is a fast guard step whose purpose is to catch
        // misconfiguration before a slow Xcode build starts.
        outputs.upToDateWhen { false }

        // Track the value as an input so Gradle knows when it changes.
        inputs.property("platformVersion", iosConfig.platformVersion)

        doLast {
            if (iosConfig.platformVersion.isBlank()) {
                throw GradleException(
                    "ERROR: 'platform_version' is not configured in ios/config/ios.properties.\n" +
                        "Please add it before building, e.g.:\n    platform_version=15.0",
                )
            }
        }
    }

    register("syncSwiftVersionToPbxproj") {
        description = "Syncs SWIFT_VERSION from ios.properties into plugin.xcodeproj/project.pbxproj"
        group = "setup"

        dependsOn("validateSwiftVersion")

        val pbxprojFile = file("$projectDir/plugin.xcodeproj/project.pbxproj")

        // Track swift_version as an input so the task re-runs when it changes.
        inputs.property("swiftVersion", iosConfig.swiftVersion)

        outputs.upToDateWhen {
            pbxprojFile.exists() &&
                pbxprojFile.readText().contains("SWIFT_VERSION = ${iosConfig.swiftVersion};")
        }

        doLast {
            if (iosConfig.swiftVersion.isBlank()) {
                throw GradleException("swift_version not set in ios/config/ios.properties")
            }

            val original = pbxprojFile.readText()
            val updated =
                original.replace(
                    Regex("SWIFT_VERSION = [0-9.]+;"),
                    "SWIFT_VERSION = ${iosConfig.swiftVersion};",
                )
            pbxprojFile.writeText(updated)

            logger.lifecycle("Synced SWIFT_VERSION = {} into {}", iosConfig.swiftVersion, pbxprojFile.absolutePath)
        }
    }

    register("syncPlatformVersionToPbxproj") {
        description = "Syncs IPHONEOS_DEPLOYMENT_TARGET from ios.properties into plugin.xcodeproj/project.pbxproj"
        group = "setup"

        dependsOn("validatePlatformVersion")

        val pbxprojFile = file("$projectDir/plugin.xcodeproj/project.pbxproj")

        // Track platform_version as an input so the task re-runs when it changes.
        inputs.property("platformVersion", iosConfig.platformVersion)

        outputs.upToDateWhen {
            pbxprojFile.exists() &&
                pbxprojFile.readText().contains("IPHONEOS_DEPLOYMENT_TARGET = ${iosConfig.platformVersion};")
        }

        doLast {
            if (iosConfig.platformVersion.isBlank()) {
                throw GradleException("platform_version not set in ios/config/ios.properties")
            }

            val original = pbxprojFile.readText()
            val updated =
                original.replace(
                    Regex("IPHONEOS_DEPLOYMENT_TARGET = [0-9.]+;"),
                    "IPHONEOS_DEPLOYMENT_TARGET = ${iosConfig.platformVersion};",
                )
            pbxprojFile.writeText(updated)

            logger.lifecycle(
                "Synced IPHONEOS_DEPLOYMENT_TARGET = {} into {}",
                iosConfig.platformVersion,
                pbxprojFile.absolutePath,
            )
        }
    }

    register("validateGodotVersion") {
        description = "Validates that the Godot version in godotDir matches the configured godotVersion and releaseType"
        group = "verification"

        dependsOn("downloadGodotHeaders")

        val expectedVersionString = "${godotConfig.godotVersion}-${godotConfig.godotReleaseType}"

        inputs.property("godotVersion", godotConfig.godotVersion)
        inputs.property("godotReleaseType", godotConfig.godotReleaseType)
        inputs.property("godotDirPath", godotDir)

        outputs.upToDateWhen {
            val vf = java.io.File("$godotDir/GODOT_VERSION")
            vf.exists() && vf.readText().trim() == expectedVersionString
        }

        doLast {
            val godotDirectory = java.io.File(godotDir)
            val versionFile = godotDirectory.resolve("GODOT_VERSION")
            if (!versionFile.exists()) {
                throw GradleException(
                    "GODOT_VERSION file not found in ${godotDirectory.absolutePath}. " +
                        "Run the 'downloadGodotHeaders' task first.",
                )
            }

            val downloadedVersion = versionFile.readText().trim()
            if (downloadedVersion != expectedVersionString) {
                throw GradleException(
                    "Godot version mismatch!\n" +
                        "  Expected (config/godot.properties): $expectedVersionString\n" +
                        "  Found    (${versionFile.absolutePath}): $downloadedVersion\n" +
                        "Ensure they match, or run 'removeGodotDirectory' then 'downloadGodotHeaders'.",
                )
            }

            logger.lifecycle("Godot version validation passed: {}", expectedVersionString)
        }
    }

    registerIosBuildTask(
        name = "buildiOSDebug",
        description = "Builds the iOS plugin (device, debug)",
        sdk = "iphoneos",
        archiveName = "ios_debug",
        derivedDataName = "ios_debug",
        isDebug = true,
    )
    registerIosBuildTask(
        name = "buildiOSRelease",
        description = "Builds the iOS plugin (device, release)",
        sdk = "iphoneos",
        archiveName = "ios_release",
        derivedDataName = "ios_release",
        isDebug = false,
    )
    registerIosBuildTask(
        name = "buildiOSDebugSimulator",
        description = "Builds the iOS plugin (simulator, debug)",
        sdk = "iphonesimulator",
        archiveName = "sim_debug",
        derivedDataName = "ios_simulator_debug",
        isDebug = true,
    )
    registerIosBuildTask(
        name = "buildiOSReleaseSimulator",
        description = "Builds the iOS plugin (simulator, release)",
        sdk = "iphonesimulator",
        archiveName = "sim_release",
        derivedDataName = "ios_simulator_release",
        isDebug = false,
    )

    register("buildiOS") {
        description = "Builds both debug and release (device)"
        group = "build"
        dependsOn("buildiOSDebug", "buildiOSRelease")
    }

    register("buildiOSSimulator") {
        description = "Builds both debug and release (simulator)"
        group = "build"
        dependsOn("buildiOSDebugSimulator", "buildiOSReleaseSimulator")
    }

    val iosBuildTasks =
        listOf("buildiOSDebug", "buildiOSDebugSimulator", "buildiOSRelease", "buildiOSReleaseSimulator")

    register("createiOSXcframeworks") {
        description = "Combines the device and simulator libraries of each build variant into an xcframework"
        group = "build"

        mustRunAfter(iosBuildTasks)

        val libDir = file("$projectDir/build/lib")
        val frameworkDir = file("$projectDir/build/framework")
        val libPath = "Products/usr/local/lib/${pluginConfig.pluginName}.a"
        val execOps = objects.newInstance<Injected>().execOps

        inputs.files(iosLibrarySources)
        inputs.files(fileTree(libDir) { include("*.xcarchive/$libPath", "*.xcarchive/$sourceFingerprintFile") })
        outputs.dir(frameworkDir)

        doLast {
            val currentFingerprint = iosSourceFingerprint()

            // Combines only libraries built from the current sources. An archive left by an earlier
            // build would otherwise put two versions of the plugin into one xcframework.
            fun createXcframework(
                variantName: String,
                archiveNames: List<String>,
            ) {
                val name = "${pluginConfig.pluginName}.$variantName.xcframework"
                val output = frameworkDir.resolve(name)
                val (current, outdated) =
                    archiveNames
                        .map { libDir.resolve("$it.xcarchive") }
                        .filter { it.resolve(libPath).exists() }
                        .partition { archive ->
                            val fingerprint = archive.resolve(sourceFingerprintFile)
                            fingerprint.exists() && fingerprint.readText() == currentFingerprint
                        }

                if (current.isEmpty()) {
                    // Godot needs both variants, so the other one isn't removed when only one is built
                    println(
                        "Skipping $name: not built from the current sources." +
                            if (output.exists()) " Keeping the one from an earlier build." else "",
                    )
                    return
                }
                outdated.forEach {
                    println("Leaving ${it.name} out of $name: not built from the current sources.")
                }

                output.deleteRecursively()
                println("Creating $name from ${current.size} slice(s): ${current.map { it.name }}")
                execOps.exec {
                    commandLine(
                        buildList {
                            add("xcodebuild")
                            add("-create-xcframework")
                            current.forEach { addAll(listOf("-library", it.resolve(libPath).absolutePath)) }
                            addAll(listOf("-output", output.absolutePath))
                        },
                    )
                }
            }

            createXcframework("debug", listOf("ios_debug", "sim_debug"))
            createXcframework("release", listOf("ios_release", "sim_release"))
        }
    }

    register<Sync>("copyiOSBuildArtifacts") {
        description = "Copies iOS build artifacts (plugin xcframeworks and addon files) to the plugin directory"
        group = "build"

        dependsOn(
            "createiOSXcframeworks",
            project(":addon").tasks.named("copyAssets"),
            project(":addon").tasks.named("generateGDScript"),
            project(":addon").tasks.named("generateiOSConfig"),
        )
        mustRunAfter(iosBuildTasks)

        val frameworkDir = file("$projectDir/build/framework")
        val destDir = file(pluginDir).resolve("ios")

        destinationDir = destDir

        doFirst {
            destDir
                .resolve("ios/framework")
                .takeIf { it.exists() }
                ?.walkBottomUp()
                ?.forEach { it.setWritable(true) }
        }

        duplicatesStrategy = DuplicatesStrategy.EXCLUDE

        // SPM dependencies aren't copied. The export plugin adds them to the exported project,
        // where Xcode resolves them. Only the plugin's own xcframeworks are copied here.
        outputs.dir(destDir)

        into("ios/plugins/${pluginConfig.pluginName}") {
            from(frameworkDir) {
                include("${pluginConfig.pluginName}.debug.xcframework/**")
                include("${pluginConfig.pluginName}.release.xcframework/**")
            }
            from("$repositoryRootDir/addon/build/output/ios/plugins") {
                include("*.gdip")
            }
        }

        from("$repositoryRootDir/addon/build/output") {
            include("addons/${pluginConfig.pluginName}/**")
            include("addons/GMPShared/**")
        }
    }

    register("checkiOSReleaseFrameworks") {
        description = "Builds the xcframeworks for a release and checks that each has a device and a simulator library"
        group = "verification"

        dependsOn("buildiOS", "buildiOSSimulator", "copyiOSBuildArtifacts")

        val frameworksDir = file("$pluginDir/ios/ios/plugins/${pluginConfig.pluginName}")
        val execOps = objects.newInstance<Injected>().execOps

        doLast {
            listOf("debug", "release").forEach { variant ->
                val framework = frameworksDir.resolve("${pluginConfig.pluginName}.$variant.xcframework")
                val infoPlist = framework.resolve("Info.plist")
                if (!infoPlist.exists()) {
                    throw GradleException("${framework.name} is missing in ${frameworksDir.absolutePath}")
                }

                val json = java.io.ByteArrayOutputStream()
                execOps.exec {
                    commandLine("plutil", "-convert", "json", "-o", "-", infoPlist.absolutePath)
                    standardOutput = json
                }

                @Suppress("UNCHECKED_CAST")
                val info = groovy.json.JsonSlurper().parseText(json.toString("UTF-8")) as Map<String, Any>

                @Suppress("UNCHECKED_CAST")
                val libraries = info["AvailableLibraries"] as List<Map<String, Any>>
                // Device libraries have no platform variant
                val missing =
                    listOf("device" to null, "simulator" to "simulator")
                        .filter { (_, platformVariant) ->
                            libraries.none { it["SupportedPlatformVariant"] == platformVariant }
                        }.map { (name, _) -> name }
                if (missing.isNotEmpty()) {
                    throw GradleException("${framework.name} has no ${missing.joinToString(" and no ")} library")
                }
                logger.lifecycle("{} contains: {}", framework.name, libraries.map { it["LibraryIdentifier"] })
            }
        }
    }

    register("installToDemoiOS") {
        description = "Copies the assembled iOS plugin to demo application's addons directory"
        group = "install"

        dependsOn("buildiOSDebug", "copyiOSBuildArtifacts")
        // Both tasks install the addon scripts
        mustRunAfter(project(":android").tasks.named("installToDemoAndroid"))

        inputs.files(project.tasks.named("copyiOSBuildArtifacts").map { it.outputs.files })
        // Not a Copy task, because that would make the whole demo its output
        outputs.dirs(
            "$demoDir/addons/${pluginConfig.pluginName}",
            "$demoDir/addons/GMPShared",
            "$demoDir/ios/plugins/${pluginConfig.pluginName}",
        )

        val fsOps = objects.newInstance<Injected>().fsOps

        doLast {
            file(demoDir)
                .resolve("ios/framework")
                .takeIf { it.exists() }
                ?.walkBottomUp()
                ?.forEach { it.setWritable(true) }

            fsOps.delete { delete(installedDemoAddonFiles(demoDir, pluginConfig.pluginName)) }
            // An xcframework from an earlier build may have slices that the new one doesn't
            val frameworksPath = "ios/plugins/${pluginConfig.pluginName}"
            file("$pluginDir/ios/$frameworksPath").listFiles().orEmpty().forEach {
                fsOps.delete { delete("$demoDir/$frameworksPath/${it.name}") }
            }

            fsOps.copy {
                from("$pluginDir/ios")
                into(demoDir)
                duplicatesStrategy = DuplicatesStrategy.WARN
            }
        }
    }

    register<Delete>("uninstalliOS") {
        description = "Removes plugin files from demo app (preserves .uid and .import files)"
        group = "uninstall"

        delete(
            fileTree("$demoDir/addons/${pluginConfig.pluginName}") {
                include("**/*")
                exclude("**/*.uid", "**/*.import")
            },
        )

        // Deletes the new nested plugin framework directory
        delete(file("$demoDir/ios/plugins/${pluginConfig.pluginName}"))

        // Preserved to clean up the .gdip file or legacy artifacts
        delete(
            file("$demoDir/ios/plugins")
                .listFiles()
                ?.filter { it.name.startsWith("${pluginConfig.pluginName}.") }
                .orEmpty(),
        )
    }

    register<Delete>("cleaniOSBuild") {
        group = "clean"
        description = "Cleans iOS build outputs"

        val iosBuildDir = layout.projectDirectory.dir("build")

        doFirst {
            val dir = iosBuildDir.asFile
            if (dir.exists()) {
                logger.lifecycle("Removing iOS build directory: ${dir.absolutePath}")
            } else {
                logger.lifecycle("iOS build directory did not exist (already clean): ${dir.absolutePath}")
            }
        }

        delete(iosBuildDir)
    }

    register<Delete>("cleaniOS") {
        group = "clean"
        description = "Cleans iOS build outputs and test results"

        dependsOn(
            "cleaniOSBuild",
            "cleaniOSTest",
        )
    }

    register<Zip>("createiOSArchive") {
        dependsOn("checkiOSReleaseFrameworks")

        group = "archive"
        archiveFileName.set("${pluginConfig.pluginName}-iOS-v${pluginConfig.pluginVersion}.zip")
        destinationDirectory.set(layout.projectDirectory.dir(archiveDir))
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE

        into("res") {
            from(layout.projectDirectory.dir("$pluginDir/ios")) {
                includeEmptyDirs = false
                // SPM dependency xcframeworks are resolved by Xcode at export time
                // and must not be included in the distributed plugin archive.
                exclude("ios/framework/**")
            }
            from("$repositoryRootDir/LICENSE") {
                into("addons/${pluginConfig.pluginName}")
            }
        }

        doLast { println("iOS zip archive created at: ${archiveFile.get().asFile.path}") }
    }

    register("bootiOSSimulator") {
        description = "Boots the configured iOS Simulator (headless) and waits until it has finished booting"
        group = "setup"

        val execOps = objects.newInstance<Injected>().execOps
        val extraProps = project.extra

        doLast {
            val listOutput = java.io.ByteArrayOutputStream()
            execOps.exec {
                commandLine("xcrun", "simctl", "list", "devices", "available", "-j")
                standardOutput = listOutput
            }

            val simulator =
                findSimulator(
                    listOutput.toString("UTF-8"),
                    iosConfig.testPlatform,
                    iosConfig.testDestinationName,
                    iosConfig.testOs,
                )
            if (simulator == null) {
                execOps.exec { commandLine("xcrun", "simctl", "list", "devices", "available") }
                throw GradleException(
                    "No available simulator matches test_platform=${iosConfig.testPlatform}, " +
                        "test_destination_name=${iosConfig.testDestinationName} and test_os=${iosConfig.testOs} " +
                        "in ios/config/ios.properties. See the list of available simulators above.",
                )
            }

            val (udid, osVersion) = simulator
            logger.lifecycle("Booting simulator {} (OS {}, UDID {})", iosConfig.testDestinationName, osVersion, udid)

            // Boots the simulator if needed (-b) and waits until it has finished booting
            val bootProcess =
                ProcessBuilder("xcrun", "simctl", "bootstatus", udid, "-b")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start()
            try {
                if (!bootProcess.waitFor(simulatorBootTimeoutSeconds, TimeUnit.SECONDS)) {
                    logger.warn(
                        "The simulator hasn't finished booting after {} seconds. Continuing without waiting for it.",
                        simulatorBootTimeoutSeconds,
                    )
                } else if (bootProcess.exitValue() != 0) {
                    logger.warn("Couldn't boot the simulator (simctl exited with code {}).", bootProcess.exitValue())
                } else {
                    logger.lifecycle("Simulator ready.")
                }
            } finally {
                bootProcess.destroy()
            }

            // Save UDID for the testiOS task to consume
            extraProps.set("SIMULATOR_UDID", udid)
        }
    }

    val pluginModuleTestScheme = "${pluginConfig.pluginModuleName}_plugin_tests"
    val testDestination =
        "platform=${iosConfig.testPlatform},name=${iosConfig.testDestinationName},OS=${iosConfig.testOs}"

    registerIosTestTask(
        name = "testiOS",
        description = "Runs iOS unit tests on iOS Device or Simulator",
        scheme = pluginModuleTestScheme,
        destination = testDestination,
    )

    register("printTestSummaryiOS") {
        description = "Runs iOS unit tests and prints a formatted summary to the console"
        group = "verification"

        val testResultsDir = file("$projectDir/build/TestResults")
        val resultBundle = testResultsDir.resolve("testiOS.xcresult")
        val execOps = objects.newInstance<Injected>().execOps

        doLast {
            if (!resultBundle.exists()) {
                printTestResultsTable(
                    emptyList(),
                    emptyNotice =
                        listOf(
                            "No xcresult bundle found — testiOS may have been skipped.",
                            "Expected location: ${resultBundle.absolutePath}",
                        ),
                )
                return@doLast
            }

            val bundlePath = resultBundle.absolutePath

            val suites = parseIosSuiteResults(execOps, bundlePath)
            val coverageRows = parseIosCoverage(execOps, bundlePath)

            printTestResultsTable(
                suites,
                emptyNotice =
                    listOf(
                        "No test results found.",
                        "Expected location: build/TestResults/testiOS.xcresult",
                    ),
            )
            printCoverageTable(
                nameHeader = "Target",
                rows = coverageRows,
                emptyNotice =
                    listOf(
                        "Coverage data not available.",
                        "Ensure -enableCodeCoverage YES was passed to xcodebuild.",
                    ),
            )

            failBuildIfTestsFailed(suites, dash = "—")
        }
    }

    register<Delete>("cleaniOSTest") {
        description = "Cleans iOS test result bundles"
        group = "clean"
        delete(file("$projectDir/build/TestResults"))
    }

    registerObjCFormatTask(
        "checkObjCFormat",
        "Checks clang-format compliance of iOS source files (dry-run)",
        dryRun = true,
    )
    registerObjCFormatTask(
        "formatObjCSource",
        "Formats iOS ObjC/C++ source files in-place using clang-format",
        dryRun = false,
    )

    registerSwiftFormatTask(
        "checkSwiftFormat",
        "Checks swiftlint compliance of Swift source files (lint only)",
        fix = false,
    )
    registerSwiftFormatTask(
        "formatSwiftSource",
        "Formats Swift source files in-place using swiftlint --fix",
        fix = true,
    )

    register("checkiOSFormat") {
        description = "Validates format in all source code"
        group = "verification"
        dependsOn(
            project(":ios").tasks.named("checkObjCFormat"),
            project(":ios").tasks.named("checkSwiftFormat"),
        )
    }

    register("applyiOSFormat") {
        description = "Formats all source code"
        group = "formatting"
        dependsOn(
            project(":ios").tasks.named("formatObjCSource"),
            project(":ios").tasks.named("formatSwiftSource"),
        )
    }
}
