//
// © 2026-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
//

plugins {
    id("base-conventions")
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.undercouch.download) apply false
    alias(libs.plugins.openrewrite) apply false
    alias(libs.plugins.node) apply false
}

// -- Load config data class ----------------------------------------------------
//
// pluginDir, repositoryRootDir, archiveDir, and all other shared extras are
// already set on project.extra by base-conventions.  pluginConfig is loaded
// here for typed member access in createMultiArchive and ktsSourceFiles().

val pluginConfig = loadPluginConfig()

allprojects {
    tasks.withType<JavaCompile> {
        options.compilerArgs.add("-Xlint:unchecked")
        options.compilerArgs.add("-Xlint:deprecation")
    }
}

// -- Helpers -------------------------------------------------------------------

/** Returns all *.gradle.kts files under addon/, android/, common/, and ios/, and the Kotlin files of build-logic. */
fun ktsSourceFiles(): List<String> {
    val repositoryRootDir: String by project.extra
    return listOf("addon", "android", "common", "ios")
        .flatMap { dir ->
            fileTree("$repositoryRootDir/$dir") {
                include("**/*.gradle.kts", "build-logic/src/**/*.kt")
                exclude("**/build/**", "**/.gradle/**", "**/node_modules/**", "godot/**", "godot-editor/**")
            }.files
        }.map { it.relativeTo(file(repositoryRootDir)).path }
        .sorted()
}

/** Returns all Ruby scripts under script/. */
fun rubySourceFiles(): List<String> {
    val repositoryRootDir: String by project.extra
    return fileTree("$repositoryRootDir/script") { include("**/*.rb") }
        .files
        .map { it.absolutePath }
        .sorted()
}

/** Returns all YAML files in the repository, except generated and downloaded ones. */
fun yamlSourceFiles(): List<String> {
    val repositoryRootDir: String by project.extra
    return fileTree(repositoryRootDir) {
        include("**/*.yml", "**/*.yaml")
        exclude(
            "**/node_modules/**",
            "**/.git/**",
            "**/build/**",
            "**/.gradle/**",
            "**/framework/**",
            "**/demo/addons/**",
            "ios/godot/**",
            "addon/godot-editor/**",
        )
    }.files.map { it.absolutePath }.sorted()
}

// -- Tasks ---------------------------------------------------------------------

tasks {
    val pluginDir: String by project.extra
    val repositoryRootDir: String by project.extra
    val archiveDir: String by project.extra

    register("build") {
        description = "Builds both Android and iOS"
        group = "build"
        dependsOn(
            project(":android").tasks.named("buildAndroid"),
            project(":ios").tasks.named("buildiOS"),
        )
    }

    register("installToDemo") {
        description = "Installs both the Android and iOS plugins to demo app"
        group = "install"
        dependsOn(
            project(":android").tasks.named("installToDemoAndroid"),
            project(":ios").tasks.named("installToDemoiOS"),
        )
    }

    register("uninstall") {
        description = "Uninstalls all plugins from demo app"
        group = "uninstall"
        dependsOn(
            project(":android").tasks.named("uninstallAndroid"),
            project(":ios").tasks.named("uninstalliOS"),
        )
    }

    register("clean") {
        description = "Cleans all build outputs"
        group = "clean"
        dependsOn(
            project(":addon").tasks.named("cleanOutput"),
            project(":android").tasks.named("clean"),
            project(":ios").tasks.named("cleaniOS"),
        )
        delete(layout.projectDirectory.dir(archiveDir))
    }

    register<Zip>("createMultiArchive") {
        dependsOn(
            project(":android").tasks.named("buildAndroidDebug"),
            project(":android").tasks.named("buildAndroidRelease"),
            project(":ios").tasks.named("checkiOSReleaseFrameworks"),
        )

        group = "archive"
        archiveFileName.set("${pluginConfig.pluginName}-Multi-v${pluginConfig.pluginVersion}.zip")
        destinationDirectory.set(layout.projectDirectory.dir(archiveDir))
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE

        into("res") {
            from(layout.projectDirectory.dir("$pluginDir/android")) { includeEmptyDirs = false }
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

        doLast { println("Multi zip archive created at: ${archiveFile.get().asFile.path}") }
    }

    register("createArchives") {
        description = "Creates both the Android and iOS zip archives"
        group = "archive"
        dependsOn(
            project(":android").tasks.named("createAndroidArchive"),
            project(":ios").tasks.named("createiOSArchive"),
            "createMultiArchive",
        )
    }

    register("test") {
        description = "Runs all tests with coverage and prints a formatted summary"
        group = "verification"
        // printTestSummary runs testDebugUnitTest and createDebugUnitTestCoverageReport
        // internally, then prints per-suite pass/fail counts and overall coverage.
        dependsOn(
            project(":android").tasks.named("printTestSummary"),
            project(":ios").tasks.named("testiOS"),
        )
    }

    register<Exec>("checkEditorConfig") {
        description = "Checks editorconfig compliance of all source files"
        group = "verification"

        workingDir = file(repositoryRootDir)

        val namePatterns =
            listOf(
                "*.gradle.kts",
                "*.properties",
                "*.json",
                "*.gd",
                "*.java",
                "*.kt",
                "*.h",
                "*.m",
                "*.mm",
                "*.swift",
                "*.sh",
                "*.rb",
                "*.toml",
                "*.xml",
            ).joinToString(" -o ") { "-name \"$it\"" }

        val excludePatterns =
            listOf("node_modules", ".git", "build", ".gradle", ".idea", "bin", "release", "framework", "site")
                .joinToString(" ") { "-not -path \"*/$it/*\"" }

        // The iOS build downloads Godot's headers into the repository, unless godot.dir in
        // config/local.properties points elsewhere. They don't follow this project's .editorconfig.
        val godotDir: String by gradle.extra
        val godotDirectory = project(":ios").file(godotDir)
        val excludeGodotDir =
            if (godotDirectory.startsWith(workingDir)) {
                "-not -path \"./${godotDirectory.relativeTo(workingDir).path}/*\""
            } else {
                ""
            }

        commandLine(
            "sh",
            "-c",
            """
            files=$(find . \( $namePatterns \) $excludePatterns $excludeGodotDir \
                -not -path "./demo/addons/*" \
                -not -name "package.json" \
                -not -name "package-lock.json")
            if [ -z "${'$'}files" ]; then
                echo "checkEditorConfig: no source files found" >&2
                exit 1
            fi
            echo "${'$'}files" | tr '\n' '\0' | xargs -0 editorconfig-checker
            """.trimIndent(),
        )
    }

    register<Exec>("checkKtsFormat") {
        description = "Checks ktlint compliance of the Kotlin files of the build (dry-run)"
        group = "verification"

        workingDir = file(repositoryRootDir)

        doFirst {
            val sourceFiles = ktsSourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException(
                    "checkKtsFormat: no *.gradle.kts files found under addon/, android/, common/, or ios/",
                )
            }
            commandLine(listOf("ktlint") + sourceFiles)
        }
    }

    register<Exec>("formatKtsSource") {
        description = "Formats the Kotlin files of the build in-place using ktlint --format"
        group = "formatting"

        workingDir = file(repositoryRootDir)

        doFirst {
            val sourceFiles = ktsSourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException(
                    "formatKtsSource: no *.gradle.kts files found under addon/, android/, common/, or ios/",
                )
            }
            commandLine(listOf("ktlint", "--format") + sourceFiles)
        }
    }

    register<Exec>("checkBashScriptFormat") {
        description = "Checks ShellCheck compliance of all shell scripts under script/"
        group = "verification"

        workingDir = file(repositoryRootDir)

        val providerFactory = providers // Capture at configuration time
        doFirst {
            val shellcheckAvailable =
                providerFactory
                    .exec {
                        commandLine("which", "shellcheck")
                        isIgnoreExitValue = true
                    }.result
                    .get()
                    .exitValue == 0
            if (!shellcheckAvailable) {
                throw GradleException(
                    "shellcheck is not installed or not on PATH.\n" +
                        "See https://github.com/koalaman/shellcheck for installation instructions.",
                )
            }

            val sourceFiles =
                fileTree("$repositoryRootDir/script") { include("**/*.sh") }
                    .files
                    .map { it.absolutePath }
                    .sorted()
            if (sourceFiles.isEmpty()) {
                throw GradleException("checkBashScriptFormat: no *.sh files found under script/")
            }

            commandLine(listOf("shellcheck") + sourceFiles)
        }
    }

    register<Exec>("applyBashScriptFormat") {
        description = "Applies ShellCheck suggested fixes to shell scripts under script/ via git apply"
        group = "formatting"

        workingDir = file(repositoryRootDir)

        val providerFactory = providers // Capture at configuration time
        doFirst {
            val shellcheckAvailable =
                providerFactory
                    .exec {
                        commandLine("which", "shellcheck")
                        isIgnoreExitValue = true
                    }.result
                    .get()
                    .exitValue == 0
            if (!shellcheckAvailable) {
                throw GradleException(
                    "shellcheck is not installed or not on PATH.\n" +
                        "See https://github.com/koalaman/shellcheck for installation instructions.",
                )
            }

            commandLine(
                "sh",
                "-c",
                "find script -name '*.sh' -print0 | xargs -0 shellcheck --format=diff | git apply --allow-empty",
            )
        }
    }

    fun checkRubocop(providers: ProviderFactory) {
        val rubocopAvailable =
            providers
                .exec {
                    commandLine("which", "rubocop")
                    isIgnoreExitValue = true
                }.result
                .get()
                .exitValue == 0
        if (!rubocopAvailable) {
            throw GradleException("rubocop is not installed or not on PATH.")
        }
    }

    register<Exec>("checkRubyScriptFormat") {
        description = "Checks Rubocop compliance of all Ruby scripts under script/"
        group = "verification"
        workingDir = file(repositoryRootDir)

        val providerFactory = providers // Capture at configuration time
        doFirst {
            checkRubocop(providerFactory)
            val sourceFiles = rubySourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException("checkRubyScriptFormat: no *.rb files found.")
            }
            commandLine(
                listOf(
                    "rubocop",
                    "--config",
                    "$repositoryRootDir/.github/config/.rubocop.yml",
                ) + sourceFiles,
            )
        }
    }

    register<Exec>("applyRubyScriptFormat") {
        description = "Applies Rubocop suggested fixes to Ruby scripts under script/"
        group = "formatting"
        workingDir = file(repositoryRootDir)
        isIgnoreExitValue = true

        val providerFactory = providers // Capture at configuration time
        doFirst {
            checkRubocop(providerFactory)
            val sourceFiles = rubySourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException("applyRubyScriptFormat: no *.rb files found.")
            }
            commandLine(
                listOf(
                    "rubocop",
                    "--config",
                    "$repositoryRootDir/.github/config/.rubocop.yml",
                    "--autocorrect",
                ) + sourceFiles,
            )
        }
    }

    fun checkYamllint(providers: ProviderFactory) {
        val yamllintAvailable =
            providers
                .exec {
                    commandLine("which", "yamllint")
                    isIgnoreExitValue = true
                }.result
                .get()
                .exitValue == 0
        if (!yamllintAvailable) {
            throw GradleException("yamllint is not installed or not on PATH.")
        }
    }

    fun checkYamlfix(providers: ProviderFactory) {
        val yamlfixAvailable =
            providers
                .exec {
                    commandLine("which", "yamlfix")
                    isIgnoreExitValue = true
                }.result
                .get()
                .exitValue == 0
        if (!yamlfixAvailable) {
            throw GradleException("yamlfix is not installed or not on PATH.")
        }
    }

    fun checkActionlint(providers: ProviderFactory) {
        val actionlintAvailable =
            providers
                .exec {
                    commandLine("which", "actionlint")
                    isIgnoreExitValue = true
                }.result
                .get()
                .exitValue == 0
        if (!actionlintAvailable) {
            throw GradleException("actionlint is not installed or not on PATH.")
        }
    }

    register<Exec>("checkYamllint") {
        description = "Checks Yamllint (style) compliance of YAML files"
        group = "verification"
        workingDir = file(repositoryRootDir)

        val providerFactory = providers // Capture at configuration time
        doFirst {
            checkYamllint(providerFactory)
            val sourceFiles = yamlSourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException("checkYamllint: no *.yml or *.yaml files found.")
            }
            commandLine(
                listOf(
                    "yamllint",
                    "--config-file",
                    "$repositoryRootDir/.github/config/.yamllint.yml",
                ) + sourceFiles,
            )
        }
    }

    register<Exec>("checkActionlint") {
        description = "Checks Actionlint (syntax) compliance of YAML files"
        group = "verification"
        workingDir = file(repositoryRootDir)

        val providerFactory = providers // Capture at configuration time
        doFirst {
            checkActionlint(providerFactory)
            commandLine("actionlint")
        }
    }

    register("checkYaml") {
        description = "Checks Yamllint (style) and Actionlint (syntax) compliance of YAML files"
        group = "verification"
        dependsOn("checkYamllint", "checkActionlint")
    }

    register<Exec>("formatYaml") {
        description = "Formats YAML files in-place using yamlfix"
        group = "formatting"
        workingDir = file(repositoryRootDir)
        isIgnoreExitValue = true

        val providerFactory = providers // Capture at configuration time
        doFirst {
            checkYamlfix(providerFactory)
            val sourceFiles = yamlSourceFiles()
            if (sourceFiles.isEmpty()) {
                throw GradleException("formatYaml: no *.yml or *.yaml files found.")
            }
            commandLine(
                listOf(
                    "yamlfix",
                    "--config-file",
                    "$repositoryRootDir/.github/config/.yamlfix.toml",
                ) + sourceFiles,
            )
        }
    }

    register("checkFormat") {
        description = "Validates format in all source code"
        group = "verification"
        dependsOn(
            project(":addon").tasks.named("checkGdscriptFormat"),
            project(":android").tasks.named("checkJavaFormat"),
            project(":android").tasks.named("checkKotlinFormat"),
            project(":android").tasks.named("checkXmlFormat"),
            project(":ios").tasks.named("checkObjCFormat"),
            project(":ios").tasks.named("checkSwiftFormat"),
            "checkKtsFormat",
            "checkBashScriptFormat",
            "checkRubyScriptFormat",
            "checkEditorConfig",
            "checkYaml",
        )
    }

    register("applyFormat") {
        description = "Formats all source code"
        group = "formatting"
        dependsOn(
            project(":addon").tasks.named("formatGdscriptSource"),
            project(":android").tasks.named("rewriteRun"),
            project(":android").tasks.named("formatKotlinSource"),
            project(":android").tasks.named("formatXml"),
            project(":ios").tasks.named("formatObjCSource"),
            project(":ios").tasks.named("formatSwiftSource"),
            "formatKtsSource",
            "applyBashScriptFormat",
            "applyRubyScriptFormat",
            "formatYaml",
        )
    }
}
