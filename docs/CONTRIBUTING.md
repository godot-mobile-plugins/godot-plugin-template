![Android CI](https://github.com/godot-mobile-plugins/godot-plugin-template/actions/workflows/android-ci.yml/badge.svg)
![iOS CI](https://github.com/godot-mobile-plugins/godot-plugin-template/actions/workflows/ios-ci.yml/badge.svg)
![Integration CI](https://github.com/godot-mobile-plugins/godot-plugin-template/actions/workflows/integration-ci.yml/badge.svg)

# <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="28"> Contributing

Thank you for your interest in contributing to the Godot PluginTemplate Plugin! This guide will help you understand the project structure, build processes, and development workflows.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Table of Contents

- [Project Structure](#-project-structure)
- [Build System Architecture](#-build-system-architecture)
- [Prerequisites](#-prerequisites)
- [Configuration](#-configuration)
- [Development Workflow](#-development-workflow)
- [Building](#-building)
- [Code Formatting](#-code-formatting)
- [Testing](#-testing)
- [Creating Releases](#-creating-releases)
- [GitHub Actions Workflows](#-github-actions-workflows)
- [Installation](#-installation)
- [Troubleshooting](#-troubleshooting)
- [Contributing Guidelines](#-contributing-guidelines)
- [Additional Resources](#-additional-resources)

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Project structure

```text
.
├-- addon/                                 # GDScript interface module
│   ├-- addon-build.gradle.kts               # Gradle build configuration for addon module
│   ├-- ?.gradle.kts                         # Any extra addon-specific Gradle configuration (configured in
│   │                                        # addon/config/addon-build.properties) for the plugin goes here
│   ├-- build/
│   │   ├-- output/                          # Generated GDScript code
│   │   ├-- integration-test/project/        # Assembled headless Godot test project (generated)
│   │   └-- test-results/integrationTest/    # Integration test JUnit XML results
│   │
│   ├-- config/
│   │   └-- addon-build.properties           # Gradle build customization for addon module
│   │
│   ├-- gmp-menu/                            # Downloaded GMP Menu archives (gitignored; default location;
│   │                                        # configurable via local.properties)
│   │
│   ├-- godot-editor/                        # Downloaded Godot editor for integration tests (gitignored;
│   │                                        # default location; configurable via local.properties)
│   │
│   └-- src/
│       ├-- main                             # Main GDScript templates
│       ├-- shared                           # GDScript templates in common with other plugins, if any
│       └-- test/integration/                # Headless Godot integration tests (runner + test suites)
│
├-- android/                               # Android platform module
│   ├-- android-build.gradle.kts             # Android build configuration
│   ├-- ?.gradle.kts                         # Any extra Android-specific Gradle configuration (configured in
│   │                                        # android/config/android-build.properties) for the plugin goes here
│   │
│   ├-- build/
│   │   └-- outputs/                         # Generated Android AAR files
│   │
│   ├-- config/
│   │   └-- android-build.properties         # Gradle build customization for android module
│   │
│   ├-- libs/                                # Godot library for Android (default location; configurable via local.properties)
│   └-- src/
│       ├-- main                             # Android source code
│       └-- test                             # Android test code
│
├-- common/                                # Gradle root - shared build configuration
│   ├-- build.gradle.kts                     # Root build configuration
│   ├-- ?.gradle.kts                         # Any extra Gradle configuration (configured in
│   │                                        # common/config/build.properties) for the plugin goes here
│   │
│   ├-- gradle.properties                    # Gradle properties
│   ├-- local.properties                     # Android SDK location (gitignored; not needed with ANDROID_HOME)
│   ├-- settings.gradle.kts                  # Gradle settings
│   ├-- build/
│   │   ├-- archive/                         # Generated archives
│   │   ├-- plugin/                          # Built plugin files
│   │   └-- reports/                         # Build reports
│   │
│   ├-- build-logic/                       # Convention plugin (precompiled script plugins)
│   │   ├-- logic.gradle.kts                 # Build script of the convention plugin
│   │   ├-- settings.gradle.kts
│   │   └-- src/main/java/
│   │       ├-- base-conventions.gradle.kts  # Core convention plugin - applied by every module
│   │       ├-- BuildConfig.kt               # Reads build.properties + per-module *-build.properties
│   │       ├-- GodotConfig.kt               # Reads godot.properties
│   │       ├-- GodotEditor.kt               # Godot editor download URL + host platform (integration tests)
│   │       ├-- IosConfig.kt                 # Reads ios/config/ios.properties
│   │       ├-- JUnitResults.kt              # Reads JUnit XML results (Android unit + integration tests)
│   │       ├-- PluginConfig.kt              # Reads plugin.properties
│   │       ├-- ProjectExtensions.kt         # loadPluginConfig(), loadGodotConfig(), loadIosConfig(), loadBuildConfig()
│   │       ├-- PropertiesExtensions.kt      # Loads .properties files, required keys, comma-separated lists
│   │       ├-- SpmDependency.kt             # Data class for spm_dependencies.json entries
│   │       └-- TestReporting.kt             # Shared TEST RESULTS / CODE COVERAGE console tables
│   │
│   ├-- config/
│   │   ├-- build.properties                 # Build-related property configuration & customization
│   │   ├-- godot.properties                 # Godot version configuration
│   │   ├-- local.properties                 # Optional: directories on this machine (gitignored)
│   │   └-- plugin.properties                # Plugin configuration
│   │
│   └-- gradle/                              # Gradle wrapper and version catalogs
│       └-- libs.versions.toml               # Dependencies and versions
│
├-- demo/                                  # Demo application
│   ├-- addons/                              # Installed plugin files
│   ├-- ios/                                 # Installed iOS plugin files (gitignored)
│   └-- *.gd                                 # Demo app scripts
│
├-- ios/                                   # iOS platform module
│   ├-- ios-build.gradle.kts                 # iOS build configuration
│   ├-- ?.gradle.kts                         # Any extra iOS-specific Gradle configuration (configured in
│   │                                        # ios/config/ios-build.properties) for the plugin goes here
│   │
│   ├-- src/
│   │   ├-- main/                            # iOS platform code
│   │   └-- test/                            # iOS test code
│   │
│   ├-- plugin.xcodeproj/                    # Xcode project
│   ├-- build/                               # iOS build outputs
│   │
│   ├-- config/
│   │   ├-- ios.properties                   # iOS configuration
│   │   ├-- ios-build.properties             # Gradle build customization for ios module
│   │   ├-- spm_dependencies.json            # SPM dependency configuration (main plugin target)
│   │   ├-- spm_test_dependencies.json       # Optional: SPM dependency configuration (test target only)
│   │   └-- *.gdip                           # Godot iOS plugin config
│   │
│   └-- godot/                               # Downloaded Godot headers (default location; configurable via local.properties)
│
├-- script/                                # Build and utility scripts
│   ├-- build.sh                             # Main build script
│   ├-- build_android.sh                     # Android build script
│   ├-- build_ios.sh                         # iOS build script
│   ├-- echocolor.sh                         # Prints colored text (used by the other scripts)
│   ├-- init.sh                              # Renames the template to create a new plugin
│   ├-- install.sh                           # Plugin installation script
│   ├-- run_gradle_task.sh                   # Gradle task runner
│   └-- spm_manager.rb                       # Ruby script for managing SPM dependencies in Xcode project
│
├-- docs/                                  # Documentation
│
└-- release/                               # Final release archives
```

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Build System Architecture

The build system is centred on a **convention plugin** living in `common/build-logic/`. This is an [included build](https://docs.gradle.org/current/userguide/composite_builds.html) whose compiled output is available on the classpath of every module build script that declares `plugins { id("base-conventions") }`.

### Config Data Classes

All plugin, Godot, iOS, and build settings are loaded once into typed immutable data classes. Project build scripts access them through `Project` extension functions - the same call pattern used throughout the Kotlin ecosystem:

| Extension function   | Data class    | Source file                                    |
|----------------------|---------------|------------------------------------------------|
| `loadPluginConfig()` | `PluginConfig` | `common/config/plugin.properties`             |
| `loadGodotConfig()`  | `GodotConfig`  | `common/config/godot.properties`              |
| `loadIosConfig()`    | `IosConfig`    | `ios/config/ios.properties` + `ios/config/spm_dependencies.json` |
| `loadBuildConfig()`  | `BuildConfig`  | `common/config/build.properties` + the three `*-build.properties` |

Usage in any module build script:

```kotlin
plugins { id("base-conventions") }

val pluginConfig = loadPluginConfig()
val godotConfig  = loadGodotConfig()
val iosConfig    = loadIosConfig()

println(pluginConfig.pluginName)        // "*Plugin"
println(godotConfig.godotAarUrl)        // full GitHub download URL
println(iosConfig.frameworks)           // List<String> - already parsed
```

### `base-conventions` Convention Plugin

Applying `id("base-conventions")` in a module build script:

1. Makes the config data classes and their loader functions available to the script. Config values are **not** copied to `project.extra`; read them through the loader functions.
2. Sets shared directory-layout extras (`pluginDir`, `repositoryRootDir`, `archiveDir`, `demoDir`, `templateDir`, `sharedTemplateDir`, `outputDir`).
3. Applies the per-module user-defined extra properties and extra Gradle scripts from `BuildConfig`, scoped by `project.path` - so `:android` only receives `BuildConfig.androidExtraProperties` / `androidExtraGradle`, `:ios` only receives the iOS equivalents, and so on.

### `IosConfig` List Fields

The `frameworks`, `embeddedFrameworks`, and `linkerFlags` fields on `IosConfig` are `List<String>`. The comma-separated values in `ios/config/ios.properties` are split and trimmed at load time, so consumers never need to parse delimiters:

```kotlin
val iosConfig = loadIosConfig()
iosConfig.frameworks         // ["Foundation.framework", "Network.framework"]
iosConfig.embeddedFrameworks // [] when empty
iosConfig.linkerFlags        // ["-ObjC"]
```

### `IosConfig` SPM Dependencies

`IosConfig` also exposes a `spmDependencies: List<SpmDependency>` field, decoded at load time from `ios/config/spm_dependencies.json`. Each `SpmDependency` entry carries three fields:

| Field      | Type           | Description                                      |
|------------|----------------|--------------------------------------------------|
| `url`      | `String`       | Git repository URL of the Swift package          |
| `version`  | `String`       | Package version (minimum in the plugin's own build, exact at export) |
| `products` | `List<String>` | SPM product names to link against                |

```kotlin
val iosConfig = loadIosConfig()
iosConfig.spmDependencies   // [SpmDependency(url="https://...", version="1.2.3", products=["ProductA"])]
```

The `addon-build.gradle.kts` `generateGDScript` and `generateSharedGDScript` tasks expose the list via the `@spmDependencies@` token. Each dependency is rendered as a GDScript dictionary literal using [StringName](https://docs.godotengine.org/en/stable/classes/class_stringname.html) key syntax (`&"key"`), and multiple entries are joined with `, ` — without outer brackets, because they are supplied by the surrounding GDScript constant:

```gdscript
# Template source:
const SPM_DEPENDENCIES: Array = [ @spmDependencies@ ]

# After token replacement (two dependencies):
const SPM_DEPENDENCIES: Array = [ {&"url": "https://github.com/owner/repo", &"version": "1.2.3", &"products": ["ProductA", "ProductB"]}, {&"url": "https://github.com/other/pkg", &"version": "2.0.0", &"products": ["ProductC"]} ]
```

> **Note:** `IosConfig.spmDependencies` only reflects `ios/config/spm_dependencies.json` (the **main plugin target**'s dependencies). The optional `ios/config/spm_test_dependencies.json` file (test-target-only SPM dependencies) is read directly by the iOS build's Gradle tasks at execution time and is **not** part of `IosConfig` or the `@spmDependencies@` token — see [SPM Dependencies](#-ios-configuration) below.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Prerequisites

### General Requirements
- **Git** - For version control
- **Bash** - For running build scripts (macOS/Linux native, Windows via WSL or Git Bash)

### Android Development
- **Java Development Kit (JDK)** - Version 17 or higher, up to the newest version that the build's Gradle version [supports](https://docs.gradle.org/current/userguide/compatibility.html). The build uses the JDK in `JAVA_HOME`, or the `java` on `PATH` if it isn't set, and compiles for Java 17 with any of them.
- **Android SDK** - With the following components:
  - Android SDK Platform Tools
  - Android SDK Build Tools (version specified in gradle)
  - Android SDK Platform (API level specified in gradle)
  - Android NDK (if building native code)

Your Android SDK directory should contain:

```text
android-sdk/
├-- build-tools/
├-- cmdline-tools/
├-- licenses/
├-- ndk/
├-- platform-tools/
├-- platforms/
└-- tools/
```

- Set the `ANDROID_HOME` environment variable to the Android SDK installation directory, or create a `local.properties` file inside the `./common` directory that locates it

Sample `local.properties` on Windows:
```properties
sdk.dir=C\:\\Users\\YourUsername\\AppData\\Local\\Android\\Sdk
```

Sample `local.properties` on Unix-like command-line:
```properties
sdk.dir=/usr/lib/android-sdk
```

The other machine-specific paths are optional and belong in `common/config/local.properties`. See [Local Configuration](#-local-configuration).

### iOS Development (macOS only)
- **Xcode** - Latest stable version recommended
- **Xcode Command Line Tools** - Install via: `xcode-select --install`
- **Ruby** - Required for SPM dependency management via `spm_manager.rb` (macOS system Ruby is sufficient)
- **xcodeproj gem** - Installed automatically by the build system if missing, or manually via: `gem install xcodeproj --user-install`

### Developer Tools (Optional - required for format checking)

These tools are needed when running `checkFormat` or `applyFormat` tasks:

- **ktlint** - Kotlin and Gradle KTS formatter: `brew install ktlint`
- **shellcheck** - Shell script linter: `brew install shellcheck`
- **editorconfig-checker** - EditorConfig compliance: `brew install editorconfig-checker`
- **clang-format** - ObjC/C++ formatter: `brew install clang-format` (iOS only)
- **swiftlint** - Swift linter/formatter: `brew install swiftlint` (iOS only)
- **gdformat** - GDScript formatter: `pip install gdtoolkit`
- **rubocop** - Ruby linter/formatter: `gem install rubocop` (also used to lint `script/spm_manager.rb`)
- **yamllint** - YAML linter: `brew install yamllint` (`checkFormat` only)
- **actionlint** - GitHub Actions workflow linter: `brew install actionlint` (`checkFormat` only)
- **yamlfix** - YAML formatter: `pip install yamlfix` (`applyFormat` only)

The build downloads Checkstyle and Prettier (with Node.js) itself.

The GitHub workflows check the format with fixed versions of these tools. If a check gives a different result locally, compare your version with the one in this table:

| Tool | Version | Set in |
|------|---------|--------|
| ktlint | 1.8.0 | `.github/actions/install-ktlint/action.yml` |
| editorconfig-checker | 3.6.1 | `.github/actions/install-ec/action.yml` |
| Checkstyle | 12.3.1 | `common/gradle/libs.versions.toml` (also used by the build) |
| Prettier | 3.10.3 | `common/gradle/libs.versions.toml` (also used by the build) |
| Prettier XML plugin | 3.4.2 | `common/gradle/libs.versions.toml` (also used by the build) |
| gdtoolkit | 4.5.0 | `.github/workflows/gdscript-style.yml` |
| SwiftLint | 0.65.1 | `.github/workflows/ios-style.yml` |
| clang-format | 23.1.8 | `.github/workflows/ios-style.yml` |
| ShellCheck | 0.11.0 | `.github/workflows/script-style.yml` |
| RuboCop | 1.85.0 | `.github/workflows/script-style.yml` |
| yamllint | 1.38.0 | `.github/workflows/yaml-style.yml` |
| actionlint | 1.7.12 | `.github/workflows/yaml-style.yml` |

To update a tool, change its version there and in this table.

### Verifying Prerequisites

```bash
# Check Java version
java -version

# macOS/iOS only
xcodebuild -version
ruby --version
gem list xcodeproj
```

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Configuration

The build files are static and shared across all GMP plugins. Any plugin-specific build customization is handled through the following configuration files:

```text
.
├-- addon/
│   ├-- ?.gradle.kts                       # Any extra addon-specific Gradle configuration (configured in
│   │                                      # addon/config/addon-build.properties) for the plugin goes here
│   └-- config/
│       └-- addon-build.properties         # Gradle build customization for addon module
│
├-- android/
│   ├-- android-build.gradle.kts           # Android build configuration
│   ├-- ?.gradle.kts                       # Any extra Android-specific Gradle configuration (configured in
│   │                                      # android/config/android-build.properties) for the plugin goes here
│   └-- config/
│       └-- android-build.properties       # Gradle build customization for android module
│
├-- common/
│   ├-- config/
│   │   ├-- build.properties               # Build-related property configuration & customization
│   │   ├-- godot.properties               # Godot version configuration
│   │   └-- plugin.properties              # Plugin configuration
│   │
│   └-- gradle/
│       └-- libs.versions.toml             # Android dependencies and versions
│
└-- ios/
    └-- config/
        ├-- ios.properties                 # iOS configuration
        ├-- ios-build.properties           # Gradle build customization for ios module
        ├-- spm_dependencies.json          # SPM dependency configuration (main plugin target)
        └-- spm_test_dependencies.json     # Optional: SPM dependency configuration (test target only)
```

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Common Configuration

The `common/config/plugin.properties` file contains core plugin settings:

```properties
# Plugin identification
pluginNodeName=...                # Name of the plugin node in Godot (e.g. MyPlugin)
pluginModuleName=...              # Snake-case module name for native symbols (e.g. my_plugin)
pluginPackage=...                 # Fully-qualified Java/Kotlin package (e.g. org.godotengine.plugin.myplugin)
pluginVersion=1.0                 # Plugin version
```

The `common/config/godot.properties` file contains core Godot version settings:

```properties
# Godot configuration
godotVersion=4.8                  # Target Godot version
godotReleaseType=stable           # Release type: stable, dev6, beta3, rc1, etc.
```

The `common/config/build.properties` file contains Gradle build-related property settings. The `gradleProjectName` key is required. Extra properties and Gradle scripts that apply only to the **root project** use a `root.` prefix:

```properties
gradleProjectName=godot-*-plugin

# Extra properties set on the root project only
root.extra.anotherProperty=property value

# Extra Gradle scripts applied to the root project only
root.gradle.another=another.gradle.kts

# Run the headless Godot integration tests (default: false when absent)
integrationTests.enabled=true

# GMP Menu release bundled into addons/GMPShared/menu/ (empty: no menu)
gmpMenuVersion=2.0
```

Per-module extra properties and scripts are configured in each module's own `*-build.properties` file (see [Build Customization](#-build-customization) below).

**Key Properties:**
- `pluginNodeName` - The name of the main plugin node used in Godot
- `pluginVersion` - Semantic version for releases
- `godotVersion` - Must match your target Godot version
- `godotReleaseType` - Determines which Godot binary to download
- `gmpMenuVersion` - [GMP Menu](https://github.com/godot-mobile-plugins/gmp-menu) release bundled with the addon (see [GMP Menu](#gmp-menu))

#### Shared scripts

Every plugin ships the scripts in `addon/src/shared/` (`GmpLogger.gd` and `SpmDependency.gd`), and they are installed into `addons/GMPShared/`. All GMP plugins in a project share that folder, so the plugin that was installed last decides which version of the scripts the project uses. Installing an older release of one plugin can therefore replace newer shared scripts that another plugin uses.

A plugin script that calls a shared function missing from the installed version doesn't compile, and the plugin then doesn't load. A version check inside the plugin can't report this, because it doesn't load either. To avoid the problem:

- **Use only the functions that every release has:** `GmpLogger.log_error()`, `log_warn()` and `log_info()`, and the functions of `SpmDependency`. `GmpLogger.error()`, `warn()` and `info()` are missing from releases built with template v7. To include the plugin name in a message, put it in the text: `GmpLogger.log_info("%s: ..." % PLUGIN_NAME)`.
- **Don't remove or change these functions**, because released plugins call them.
- **Put new helper functions in the plugin's own folder**, not in the shared scripts. If the script has a `class_name`, make it specific to the plugin.

The `test_gmp_shared_compatibility.gd` integration test checks the first two rules. It is the same in every plugin, so copy it unchanged when you sync a plugin with the template.

#### GMP Menu

Every plugin ships the GMP Menu editor plugin in `addons/GMPShared/menu/`. It is not part of this repository: the `downloadGmpMenu` task downloads `GmpMenu-v<gmpMenuVersion>.zip` from the [gmp-menu releases](https://github.com/godot-mobile-plugins/gmp-menu/releases), and `installGmpMenu` extracts it into the addon output whenever the GDScript is generated. The release includes `gmp.json`, the plugin catalog the menu shows when the Godot editor is offline.

To update the menu, change `gmpMenuVersion` in `common/config/build.properties`. Downloaded archives are cached in `addon/gmp-menu/`; delete an archive to download it again. When the plugin is enabled in the editor, it also enables the GMP Menu.

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Build Customization

Plugin-specific build customizations can be configured in the following files.

`common/config/build.properties` for root-project customizations. The `root.` prefix scopes each entry to the root project only:

```properties
# Set plugin-specific extra properties on the root project
#root.extra.myProperty=value

# Configure plugin-specific Gradle scripts for the root project
#root.gradle.extraGradle=extra.gradle.kts
```

`addon/config/addon-build.properties` for addon-module build customizations:

```properties
# Set plugin-specific extra properties for addon module
#extra.myProperty=value

# Configure plugin-specific Gradle scripts for addon module
#gradle.extraGradle=extra.gradle.kts
```

`android/config/android-build.properties` for android-module build customizations:

```properties
# Set plugin-specific extra properties for android module
#extra.myProperty=value

# Configure plugin-specific Gradle scripts for android module
#gradle.extraGradle=extra.gradle.kts
```

`ios/config/ios-build.properties` for ios-module build customizations:

```properties
# Set plugin-specific extra properties for ios module
#extra.myProperty=value

# Configure plugin-specific Gradle scripts for ios module
#gradle.extraGradle=extra.gradle.kts
```

Each `extra.*` key sets a Gradle extra property on the corresponding module's project. Each `gradle.*` key applies the named Gradle script file to that module via `project.apply(from = …)`. Paths of extra scripts are relative to the directory of the module (`common/` for `root.gradle.*`), for example `config/extra.gradle.kts`. Absolute paths also work.

The `extra.*` keys of the `:addon` module are also GDScript tokens: `extra.myProperty` replaces `@myProperty@`. A value with commas becomes a list of quoted strings. Write `\\,` for a comma that doesn't separate entries.

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Local Configuration

Machine-specific paths go into two files. Both are gitignored and must be created locally:

| File | Properties | Read by |
|------|------------|---------|
| `common/local.properties` | `sdk.dir` | Android Gradle plugin and Android Studio |
| `common/config/local.properties` | `godot.dir`, `lib.dir`, `godot.editor.dir`, `gmp.menu.dir` | This project's build |

The Android Gradle plugin only looks for `sdk.dir` in `common/local.properties`, so the build prints a warning if it's in `common/config/local.properties`.

The properties of the second file also work in `common/local.properties`, where earlier versions of the template kept them. If both files set the same property, `common/config/local.properties` takes precedence.

#### Android SDK Location

Set `sdk.dir` in `common/local.properties`. If the `ANDROID_HOME` environment variable points to the SDK, you don't need this file.

```properties
# Windows
sdk.dir=C\:\\Users\\YourUsername\\AppData\\Local\\Android\\Sdk

# macOS/Linux
sdk.dir=/Users/YourUsername/Library/Android/sdk

# Linux (alternate)
sdk.dir=/usr/lib/android-sdk
```

#### Godot Directory (iOS - optional)

By default, the iOS build downloads the Godot headers into `ios/godot/` inside the project. If you want to keep them elsewhere on your machine (e.g. to share it across multiple plugin projects), set `godot.dir` in `common/config/local.properties`:

```properties
# Use a shared Godot headers directory outside the project
godot.dir=/path/to/your/shared/godot
```

When `godot.dir` is not set, the build uses the `ios/godot/` directory. The path supports `~` and environment variable expansion.

#### Godot Android Library (AAR - optional)

By default, the Godot Android AAR libary file is expected to be placed inside `android/libs/` directory inside the project. If you want to use a location elsewhere on your machine (e.g. to share it across multiple plugin projects), set `lib.dir` in `common/config/local.properties`:

```properties
# Use a shared Godot AAR library directory outside the project
lib.dir=/path/to/your/shared/aar
```

When `lib.dir` is not set, the build uses the `android/libs/` directory. The path supports `~` and environment variable expansion.

#### Godot Editor Directory (integration tests - optional)

The integration tests download the Godot editor for the version in `common/config/godot.properties` into `addon/godot-editor/`. To keep one cached copy for several plugin projects, set `godot.editor.dir` in `common/config/local.properties`:

```properties
# Cache the Godot editor used by the integration tests outside the project
godot.editor.dir=/path/to/your/shared/godot-editor
```

The editor is stored in a `<version>-<releaseType>/<platform>/` subdirectory, so different Godot versions can be cached side by side.

#### GMP Menu Directory (optional)

The GMP Menu release archives are cached in `addon/gmp-menu/`. To share them across plugin projects, set `gmp.menu.dir` in `common/config/local.properties`:

```properties
# Cache the GMP Menu release archives outside the project
gmp.menu.dir=/path/to/your/shared/gmp-menu
```

**Note:** The Godot headers directory must contain a `GODOT_VERSION` file whose content matches `<godotVersion>-<godotReleaseType>` from `common/config/godot.properties`, for example `4.8-stable`. The `downloadGodotHeaders` Gradle task creates this file automatically when it downloads the headers. If the directory already exists but contains a different version, the build will fail with a clear error message - run `./script/build_ios.sh -gG` to remove the old directory and re-download the correct version.

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> iOS Configuration

The `ios/config/ios.properties` file contains iOS-specific settings:

```properties
# iOS deployment target
platform_version=15.0

# Swift language version (required - must match your Xcode project)
swift_version=5.9

# iOS system framework dependencies (comma-separated)
frameworks=Foundation.framework,...

# Embedded iOS external framework dependencies (comma-separated; may be empty)
# Use this for vendored or prebuilt xcframeworks that are NOT managed by SPM.
# SPM packages should be declared in spm_dependencies.json instead.
embedded_frameworks=res://ios/framework/*.xcframework,...

# Linker flags (comma-separated; may be empty). Commas inside a flag need two backslashes.
flags=-ObjC,-Wl\\,-weak_framework\\,Foo

# Files to include in the app bundle
bundle_files=res://assets/VisionPlugin/face_landmarker.task

# iOS Simulator used by the testiOS task (see iOS Unit Tests below)
test_platform=iOS Simulator
test_destination_name=iPhone 17
test_os=latest
```

The `frameworks`, `embedded_frameworks`, `flags`, and `bundle_files` values are comma-separated lists. The build system parses them into typed lists at configuration time (`IosConfig.kt`) - blank entries are ignored. For a comma inside an entry, write `\\,`, as in the `flags` example above, which has the entries `-ObjC` and `-Wl,-weak_framework,Foo`. A single backslash isn't enough, because it is dropped when a `.properties` file is loaded. Values are used as-is for token replacement in GDScript templates and passed directly to `xcodebuild`.

`test_platform`, `test_destination_name`, and `test_os` configure the simulator used to run iOS unit tests - they are matched against `xcrun simctl list devices` to boot a simulator and build the `xcodebuild -destination` value (see [iOS Unit Tests](#ios-unit-tests)). With `test_os=latest`, the newest installed runtime that has the device is used. Set a version, for example `26.4` or `26`, to use that runtime instead; patch versions are ignored. Unlike the other `ios.properties` values, these are **not** exposed as GDScript tokens.

GDScript templates may reference the following tokens for iOS values set in `ios.properties` and `spm_dependencies.json`:

| Token                    | Source                        | GDScript type  |
|--------------------------|-------------------------------|----------------|
| `@iosFrameworks@`        | `frameworks` (ios.properties) | quoted strings |
| `@iosEmbeddedFrameworks@`| `embedded_frameworks`         | quoted strings |
| `@iosLinkerFlags@`       | `flags`                       | quoted strings |
| `@iosBundleFiles@`       | `bundle_files`                | quoted strings |
| `@spmDependencies@`      | `spm_dependencies.json`       | GDScript dicts |

The `@spmDependencies@` token produces GDScript dictionary literals with StringName keys and no outer brackets (see [`IosConfig` SPM Dependencies](#iosconfig-spm-dependencies) for the exact format).

SPM dependencies are configured in the `ios/config/spm_dependencies.json` file in the following format:

```json
[
  {
    "url": "https://github.com/Alamofire/Alamofire",
    "version": "5.8.1",
    "products": [
      "Alamofire",
      "AlamofireImage"
    ]
  },
  {
    "url": "https://github.com/kishikawakatsumi/KeychainAccess",
    "version": "4.2.2",
    "products": [
      "KeychainAccess"
    ]
  }
]
```

If the plugin has no SPM dependencies, remove the file or leave the list empty:

```json
[

]
```

Dependencies declared in `spm_dependencies.json` are added to the **main plugin target** (`<pluginModuleName>_plugin`) as compile-only (`--no-link`) dependencies via `script/spm_manager.rb` - they're available for the Swift compiler to resolve imports against, but are not linked into the plugin's static library. The exported app links them itself (see [SPM packages at export time](#spm-packages-at-export-time)).

To change a dependency's version, edit its `version` and run `./script/build_ios.sh -P`. This updates the package's version in the Xcode project, whether the new version is higher or lower, and resolves the packages again. Commit the changes to `project.pbxproj` and `Package.resolved` along with the JSON file. Package references that were set to a branch, revision or version range in Xcode are left as they are, with a warning.

The Xcode project can hold only one version per package URL. If entries in `spm_dependencies.json` and `spm_test_dependencies.json` give the same URL different versions, `updateSPMDependencies` fails.

#### Test-only SPM Dependencies

If a package is needed only by the XCTest target (e.g. a mocking or test-assertion library), declare it in the optional `ios/config/spm_test_dependencies.json` file, using the same `url`/`version`/`products` format as `spm_dependencies.json`. Dependencies in this file are added to the `<pluginModuleName>_plugin_tests` target as normal (compile **and** link) dependencies and are never injected into the main plugin target. If the file does not exist, no test-only dependencies are added and `updateSPMDependencies` logs a warning and skips that step.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Development Workflow

### Initial Setup

1. **Clone the repository:**
   ```bash
   git clone https://github.com/godot-mobile-plugins/godot-plugin-template.git
   cd godot-plugin-template
   ```

2. **Configure Android SDK:**
   ```bash
   echo "sdk.dir=/path/to/your/android-sdk" > common/local.properties
   ```

3. **First build:**
   ```bash
   # Android only
   ./script/build.sh -a -- -b

   # iOS only (macOS) - downloads Godot automatically
   ./script/build.sh -i -- -A
   ```

### Making Changes

1. **Edit source code:**
   - Android: `android/src/main/`
   - iOS: `ios/src/`
   - GDScript templates: `addon/src/`

2. **Build and test:**
   ```bash
   # Quick Android build
   ./script/build.sh -a -- -b

   # Run unit tests (Android + iOS)
   ./script/build.sh -t

   # Install to demo app
   ./script/build.sh -D

   # Run demo in Godot to test
   cd demo
   godot project.godot
   ```

3. **Iterate:**
   - Make changes
   - Rebuild with `./script/build.sh -a -- -cb` or  `./script/build.sh -i -- -cb`
   - Test in demo app
   - Repeat until tests pass

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Building

There are three main build scripts located in the `script` directory.

- `build.sh` - the main build script
- `build_android.sh` - build script for Android platform
- `build_ios.sh` - build script for iOS platform

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Cross-Platform Builds

Cross-platform builds with the `build.sh` script.

#### Build Options

| Option | Description |
|--------|-------------|
| `-a` | Build plugin for Android platform (`-a -- -h` for all options) |
| `-i` | Build plugin for iOS platform (`-i -- -h` for all options) |
| `-b` | Build plugin for both Android and iOS platforms |
| `-c` | Remove existing builds |
| `-C` | Remove existing builds and archives |
| `-d` | Uninstall plugin from demo app |
| `-D` | Install plugin to demo app |
| `-f` | Fix source code format issues |
| `-A` | Create Android release archive |
| `-I` | Create iOS release archive |
| `-M` | Create multi-platform release archive |
| `-R` | Create all release archives |
| `-t` | Run tests (Android + iOS) |
| `-v` | Verify source code format compliance |

#### Output Locations

- **GDScript code:** `addon/build/output/` (files deleted or renamed in the sources are removed here, in the built plugin and in the demo)
- **Debug AAR:** `android/build/outputs/aar/*-debug.aar`
- **Release AAR:** `android/build/outputs/aar/*-release.aar`
- **Built plugin:** `common/build/plugin/`
- **Release archive:** `release/PluginTemplatePlugin-*-v*.zip`

---

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Android Builds

#### Quick Reference

```bash
# Clean and build Android debug
./script/build.sh -a -- -cb

**Note:** Options after `--` are passed to `build_android.sh`

# Clean and build Android release
./script/build.sh -a -- -cbr

# Install Android plugin to demo app
./script/build_android.sh -D

# Uninstall Android plugin from demo app
./script/build_android.sh -d

# Create Android release archive
./script/build_android.sh -R
```

#### Build Options

| Option | Description |
|--------|-------------|
| `-b` | Build plugin for Android platform (debug build variant by default) |
| `-c` | Clean Android build |
| `-d` | Uninstall Android plugin from demo app |
| `-D` | Install Android plugin to demo app |
| `-f` | Fix source code format issues |
| `-h` | Display script usage information |
| `-r` | Build Android plugin with release build variant |
| `-R` | Create Android release archive |
| `-t` | Run Android unit tests (prints per-suite pass/fail table and code coverage) |
| `-v` | Verify source code format compliance |

#### Android Studio

If using Android Studio, make sure to open the root Gradle project from the `common` directory.

---

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> iOS Builds

#### Quick Reference

```bash
# Clean and run iOS debug build
./script/build.sh -i -- -cb

**Note:** Options after `--` are passed to `build_ios.sh`

# Full build (first time - downloads Godot headers automatically)
./script/build_ios.sh -A

# Clean and rebuild (reuses existing Godot headers)
./script/build_ios.sh -ca

# Full clean rebuild (removes Godot headers directory first)
./script/build_ios.sh -cgA

# Clean, build for devices and the simulator, and create archive
./script/build_ios.sh -cR

# Debug build for simulator
./script/build_ios.sh -bs

# Release build for simulator
./script/build_ios.sh -Bs

# Install iOS plugin to demo app
./script/build_ios.sh -D

# Uninstall iOS plugin from demo app
./script/build_ios.sh -d

# Resolve SPM dependencies only
./script/build_ios.sh -r
```

#### Build Options

| Option | Description |
|--------|-------------|
| `-a` | Update SPM packages and build both debug and release variants |
| `-A` | Download Godot headers, update SPM packages, and build both debug and release variants |
| `-b` | Run debug build (device); combine with `-s` for simulator |
| `-B` | Run release build (device); combine with `-s` for simulator |
| `-c` | Clean existing build |
| `-d` | Uninstall iOS plugin from demo app |
| `-D` | Install iOS plugin to demo app |
| `-f` | Fix source code format issues |
| `-g` | Remove Godot headers directory |
| `-G` | Download Godot headers |
| `-h` | Display help |
| `-p` | Remove SPM packages and build artifacts |
| `-P` | Add SPM packages from configuration |
| `-r` | Resolve SPM dependencies |
| `-R` | Create release archive (builds debug and release, for devices and the simulator) |
| `-s` | Simulator build; use with `-b` for simulator debug, `-B` for simulator release |
| `-t` | Run iOS unit tests (requires macOS and Xcode; Godot headers must be present) |
| `-v` | Verify source code format compliance |

#### Build Process Explained

The iOS build process involves several steps that are orchestrated automatically:

1. **Download Godot Headers** (if needed):
   - Downloads a pre-built Godot headers archive from the [godot-ios-builds releases](https://github.com/godot-mobile-plugins/godot-ios-builds/releases)
   - Version is determined by `godotVersion` and `godotReleaseType` in `godot.properties`
   - Extracted to `ios/godot/` by default, or to the path set by `godot.dir` in `common/config/local.properties`
   - The download is skipped if the correct version is already present (checked via a `GODOT_VERSION` file), and runs again if the directory has been removed
   - If the directory exists but contains a different version, the build fails with a clear error - run `./script/build_ios.sh -gG` to switch versions

2. **Validate Swift Version**:
   - Reads `swift_version` from `ios/config/ios.properties`
   - Fails early with a clear error if the property is missing or blank
   - Syncs the version into `plugin.xcodeproj/project.pbxproj` automatically

3. **Validate Godot Version**:
   - Confirms the `GODOT_VERSION` file in the Godot headers directory matches `godotVersion` and `godotReleaseType` in `godot.properties`

4. **Update & Resolve SPM Packages**:
   - Reads main-target dependency definitions from `ios/config/spm_dependencies.json` and injects them into the `<pluginModuleName>_plugin` target via `script/spm_manager.rb` (requires Ruby and the `xcodeproj` gem) as compile-only (`--no-link`) dependencies
   - If `ios/config/spm_test_dependencies.json` exists, injects its dependencies into the `<pluginModuleName>_plugin_tests` target as normal compile-and-link dependencies (see [Test-only SPM Dependencies](#test-only-spm-dependencies))
   - Resolves the packages of both targets with `xcodebuild -resolvePackageDependencies`, and fails if that fails

5. **Build XCFrameworks**:
   - Builds up to four variants via `xcodebuild archive` against the `plugin.xcodeproj/project.xcworkspace` workspace:
     - `buildiOSDebug` - device (arm64), debug
     - `buildiOSRelease` - device (arm64), release
     - `buildiOSDebugSimulator` - simulator (arm64/x86_64), debug
     - `buildiOSReleaseSimulator` - simulator (arm64/x86_64), release
   - The `-s` flag selects simulator variants; without it, device variants are built. Release archives (`-R`) always get all four variants
   - Archives are created as `.xcarchive` bundles under `ios/build/lib/`
   - After archiving, any compiled object files belonging to linked SPM dependencies are stripped from the plugin's own static library with `ar -d` (Xcode's `--no-link` only prevents Frameworks-phase linking - it still archives every compiled SPM object into the `.a` via `libtool`), so the resulting `{PluginName}.a` contains only the plugin's own object files
   - `createiOSXcframeworks` assembles one XCFramework per variant in `ios/build/framework/`. It combines the device and simulator slices that were built from the current sources, and leaves out a slice from an earlier version. For both slices, run the device build and the simulator build without changing the sources in between
   - `createiOSArchive` and `createMultiArchive` run `checkiOSReleaseFrameworks` first. It builds all four variants, and fails if an XCFramework is missing or lacks the device or the simulator library
   - **Only the plugin's own xcframeworks** (`PluginName.debug.xcframework`, `PluginName.release.xcframework`) are copied into the plugin directory and included in release archives
   - SPM dependency xcframeworks produced in `ios/build/DerivedData/` are **not** bundled in the archive; Xcode resolves them for the exported project (see [SPM packages at export time](#spm-packages-at-export-time))

#### Output Locations

- **Godot headers:** `ios/godot/` (default) or path set by `godot.dir` in `common/config/local.properties`
- **Godot iOS Simulator library (test runs only):** `<godot dir>/bin/libgodot.ios.template_debug.arm64.simulator.a`, downloaded automatically by `downloadGodotiOSLibrary` when `testiOS` runs and the library is missing
- **Build artifacts:** `ios/build/`
- **xcarchives:** `ios/build/lib/ios_debug.xcarchive`, `ios_release.xcarchive`, `sim_debug.xcarchive`, `sim_release.xcarchive`
- **Plugin XCFrameworks:** `ios/build/framework/PluginTemplatePlugin.debug.xcframework`, `PluginTemplatePlugin.release.xcframework`
- **Release archive:** `release/PluginTemplatePlugin-iOS-v*.zip`

> **Note:** Release archives (iOS and Multi) contain only the plugin's own xcframeworks. SPM dependency xcframeworks are intentionally excluded.

#### SPM packages at export time

When a project that uses the plugin is exported for iOS, the plugin's export script passes the URL, version and products of each package in `spm_dependencies.json` to Godot's `add_apple_embedded_platform_spm_package()`. Godot adds the packages to the exported Xcode project with exactly these versions, and Xcode resolves and links them there. The plugin's own build can use newer versions: it accepts any version from the listed one up to the next major version, and `Package.resolved` records the one it uses. That file isn't in the release archives and has no effect on the exported project.

The packages must also support the iOS Simulator, on both arm64 and x86_64. Otherwise the simulator variants, and with them the release archives, can't be built.

#### Running in the iOS Simulator

The release archives contain the plugin for devices and for the simulator, and Xcode picks the one it needs. To run an app that uses the plugin in the simulator:

1. Set the project's rendering method for mobile (`rendering/renderer/rendering_method.mobile`) to `gl_compatibility`, as in the demo app. The Mobile renderer doesn't start in the simulator with Godot 4.8.
2. Export the project for iOS with **Export Project Only** enabled.
3. Open the exported project in Xcode, select a simulator, and run it.

Plugin versions released before the archives contained simulator builds fail in step 3 with "While building for iOS Simulator, no library for this platform was found".

To run the demo app in the simulator with a local build, build both variants for devices and for the simulator before you install the plugin:

```bash
./script/build_ios.sh -bB
./script/build_ios.sh -sbB
./script/build_ios.sh -D
```

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Code Formatting

The project enforces consistent formatting across all source languages. Two aggregate tasks are available via the main build script:

```bash
# Verify all source code format compliance
./script/build.sh -v

# Fix all source code format issues
./script/build.sh -f
```

These delegate to the following per-language Gradle sub-tasks:

| Check task | Fix task | Language | Tool | Module |
|------------|----------|----------|------|--------|
| `checkGdscriptFormat` | `formatGdscriptSource` | GDScript | gdformat | addon |
| `checkJavaFormat` | `rewriteRun` | Java | Checkstyle / OpenRewrite | android |
| `checkKotlinFormat` | `formatKotlinSource` | Kotlin | ktlint | android |
| `checkXmlFormat` | `formatXml` | XML | Prettier | android |
| `checkObjCFormat` | `formatObjCSource` | ObjC / C++ | clang-format | ios |
| `checkSwiftFormat` | `formatSwiftSource` | Swift | swiftlint | ios |
| `checkKtsFormat` | `formatKtsSource` | Gradle KTS, and Kotlin in `common/build-logic/` | ktlint | common |
| `checkBashScriptFormat` | `applyBashScriptFormat` | Bash | shellcheck | common |
| `checkRubyScriptFormat` | `applyRubyScriptFormat` | Ruby | Rubocop | common |
| `checkYaml` | `formatYaml` | YAML | yamllint, actionlint / yamlfix | common |
| `checkEditorConfig` | _(n/a)_ | All source and config files except Markdown and YAML | editorconfig-checker | common |

Sub-tasks can also be run individually. For example, to check only GDScript formatting:

```bash
cd common
./gradlew :addon:checkGdscriptFormat
```

Sub-tasks that require external tools (`ktlint`, `shellcheck`, `editorconfig-checker`, `clang-format`, `swiftlint`, `gdformat`, `rubocop`, `yamllint`, `actionlint`, `yamlfix`) will fail with a clear error if the tool is not found on `PATH`. See [Prerequisites](#-prerequisites) for installation instructions.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Testing

### Running All Tests

Run unit tests for both platforms with a single command from the repository root:

```bash
./script/build.sh -t
```

This delegates to `:android:printTestSummary` and `:ios:testiOS` in sequence. The command exits non-zero if any test on either platform fails.

In order to clean test results and rerun tests, use the following options:

```bash
./script/build.sh -ct
```

---

### Android Unit Tests

Android tests are written with **JUnit 6** and **Mockito** and live under `android/src/test/`.

#### Running Android tests

```bash
# Run all Android tests, print per-suite summary, and show coverage
./script/build_android.sh -t

# Or via Gradle directly
cd common
./gradlew :android:printTestSummary
```

#### What the pipeline does

The `printTestSummary` Gradle task orchestrates three steps automatically:

| Step | Gradle Task | Description |
|------|-------------|-------------|
| 1 | `testDebugUnitTest` | Runs all JUnit 6 tests. When it runs as part of `printTestSummary`, `ignoreFailures=true` is set so coverage always runs even if tests fail. |
| 2 | `createDebugUnitTestCoverageReport` | Generates the JaCoCo XML and HTML coverage report. |
| 3 | `printTestSummary` | Prints a per-suite pass/fail table and overall coverage summary to the console, then exits non-zero if any tests failed. |

Without `printTestSummary`, for example with `./gradlew :android:testDebugUnitTest` or `:android:test`, or from an IDE, `testDebugUnitTest` itself fails the build when a test fails. The coverage report and the tables aren't generated then.

`printTestSummary` reads the JUnit XML results and the JaCoCo XML report itself (Android-specific). The tables and the failure check come from the shared build logic in `common/build-logic/src/main/java/TestReporting.kt`, which iOS also uses (see [Shared test reporting](#shared-test-reporting)).

#### Test dependencies

Test library versions are managed in `common/gradle/libs.versions.toml`. The version catalog uses a naming convention to assign dependencies to the correct configurations automatically:

| Alias prefix | Gradle configuration |
|---|---|
| `test-` | `testImplementation` |
| `test-runtime-` | `testRuntimeOnly` |

Current test dependencies:

| Library | Version | Purpose |
|---------|---------|---------|
| `org.junit.jupiter:junit-jupiter` | 6.0.3 | JUnit 6 test runner |
| `org.mockito:mockito-core` | 5.23.0 | Mocking framework |
| `org.mockito:mockito-junit-jupiter` | 5.23.0 | JUnit Mockito integration |
| `io.mockk:mockk` | 1.13.17 | Mocking framework for Kotlin |
| `org.junit.platform:junit-platform-launcher` | 6.0.3 | Required test runtime launcher |
| `org.khronos:opengl-api` | gl1.1-android-2.1_r1 | OpenGL classes needed at test runtime |

#### Output

- **HTML coverage report:** `android/build/reports/coverage/test/debug/index.html`
- **XML coverage report:** `android/build/reports/coverage/test/debug/report.xml`
- **Test results XML:** `android/build/test-results/testDebugUnitTest/`

#### Writing new Android tests

Place new test files under `android/src/test/java/` (or `kotlin/`) mirroring your main source package. JUnit 6, Mockito and MockK (for Kotlin) are available without any additional configuration.

---

### iOS Unit Tests

iOS tests are written with **XCTest** and live under `ios/src/test/unit/`. There are two test files:

| File | Language | Coverage |
|------|----------|---------|
| `PluginTemplateTests.swift` | Swift | `PluginTemplate` class — init, `isActiveKey`, `onThisHappened` callback, ObjC bridging, concurrency |
| `PluginTemplateLoggerTests.mm` | Objective-C++ | `plugin_template_log` global — initialization, all log levels, format string handling |

The tests are compiled into the `plugin_template_plugin_tests` Xcode test bundle target, which declares a dependency on the main `plugin_template_plugin` static library target. The Xcode scheme used by the build system is `plugin_template_plugin_tests`, run against the `plugin.xcodeproj/project.xcworkspace` workspace (rather than the bare `.xcodeproj`) so that SPM test dependencies resolve correctly.

#### Running iOS tests

```bash
# Run all iOS tests and print a pass/fail + coverage summary
./script/build_ios.sh -t

# Or via Gradle directly
cd common
./gradlew :ios:testiOS
```

> **Note:** iOS tests require macOS and Xcode. Godot headers and the Godot iOS Simulator debug library are downloaded automatically as part of the `testiOS` task graph whenever they're missing - there's no need to run `./script/build_ios.sh -G` first.

#### What the pipeline does

Running `testiOS` triggers the following, in order:

1. **Download prerequisites** - `downloadGodotHeaders` and `downloadGodotiOSLibrary` fetch the Godot headers and the `libgodot.ios.template_debug.arm64.simulator.a` static library into the configured Godot directory.
2. **Validate configuration** - `validateGodotVersion` and `validateSwiftVersion` check the downloaded Godot version and the configured `swift_version`; `syncSwiftVersionToPbxproj` writes `swift_version` into `project.pbxproj`.
3. **Resolve SPM dependencies** - `resolveSPMDependencies` resolves both the plugin and test schemes.
4. **Boot the simulator** - `bootiOSSimulator` looks up the simulator that matches `test_platform`, `test_destination_name` and `test_os` in `ios/config/ios.properties` via `xcrun simctl list devices`, boots it headlessly, and waits (up to 2 minutes) for it to finish booting.
5. **Run the tests**, with code coverage enabled, against the booted simulator:
   ```
   xcodebuild test
     -workspace ios/plugin.xcodeproj/project.xcworkspace
     -scheme plugin_template_plugin_tests
     -destination 'id=<booted simulator UDID>'
     -derivedDataPath ios/build/DerivedData
     -resultBundlePath ios/build/TestResults/testiOS.xcresult
     -enableCodeCoverage YES
     GODOT_DIR=<godot dir>
     SWIFT_VERSION=<swift_version>
   ```
   If no simulator UDID is available (e.g. `bootiOSSimulator` was skipped and `SIMULATOR_UDID` isn't set in the environment), the destination falls back to `platform=<test_platform>,name=<test_destination_name>,OS=<test_os>` built from `ios.properties`.
6. **Print a summary** - `testiOS` is `finalizedBy` `printTestSummaryiOS`, which reads the `.xcresult` bundle with `xcrun xcresulttool` and `xcrun xccov` (iOS-specific) and prints the shared TEST RESULTS table (per-suite pass/fail counts) and CODE COVERAGE table (line coverage per target). See [Shared test reporting](#shared-test-reporting).

The build fails in either of these cases:

- **A test failed:** `printTestSummaryiOS` fails the build after printing the tables.
- **`xcodebuild` failed but no test did**, for example because the tests don't compile: `testiOS` fails with `xcodebuild test exited with code <n>, but no test failed`. The summary then prints `No test results found`, and the cause is in the `xcodebuild` output above it.

`testiOS` is skipped as `UP-TO-DATE` only after a run without failures. After a failed or interrupted run, the next `testiOS` runs the tests again.

#### Output

- **Test result bundle:** `ios/build/TestResults/testiOS.xcresult`
- **Console summary:** printed automatically after every `testiOS` run by `printTestSummaryiOS`

#### Xcode project wiring

The test target is wired into the Xcode project as follows:

| Concern | Detail |
|---------|--------|
| Target name | `plugin_template_plugin_tests` |
| Product type | `com.apple.product-type.bundle.unit-test` |
| Scheme file | `ios/plugin.xcodeproj/xcshareddata/xcschemes/plugin_template_plugin_tests.xcscheme` |
| Linked library | `libplugin_template_plugin.a` (the main plugin target) |
| Target dependency | `plugin_template_plugin` (built before tests run) |
| Header search paths | `$(CONFIGURATION_TEMP_DIR)/plugin_template_plugin.build/DerivedSources`, `$(SRCROOT)/src/test/fixtures`, `$(SRCROOT)/src/main` |

#### Writing new iOS tests

Swift tests: add a new `XCTestCase` subclass to `ios/src/test/unit/` and register the file in the `plugin_template_plugin_tests` target's Sources build phase in `project.pbxproj`.

Objective-C++ tests: add a `.mm` file to `ios/src/test/unit/`. Import `plugin_template_logger.h` for logger access or `plugin_template_plugin.h` for the plugin class. Add the file to the Sources build phase the same way.

> **Note on Godot engine classes:** `PluginTemplatePlugin` (the `Object` subclass), `plugin_template_plugin_init()`, and `plugin_template_plugin_deinit()` all depend on `memnew`/`memdelete` and `Engine::get_singleton()`, which are Godot engine internals unavailable in a plain XCTest host. Test those paths using GDScript integration tests via the Godot editor or the [GUT](https://github.com/bitwes/Gut) framework instead.

---

### Integration Tests (headless Godot)

The integration tests start the Godot editor binary in headless mode (no window) and check the plugin's GDScript side: that the generated addon files load without errors, that the `PluginTemplate` node behaves correctly when the mobile (Android/iOS) part of the plugin is missing, as on desktop, and that the export plugins add the right libraries and settings to an export. They use a small custom runner and do not need the Android SDK, Xcode, or a device. Supported on macOS and Linux.

#### Enabling

The tests are controlled by `integrationTests.enabled` in `common/config/build.properties`:

```properties
integrationTests.enabled=true
```

When the key is `false` or absent, `runIntegrationTests` only prints a notice; nothing is downloaded.

#### Configuring

- **Godot version:** taken from `godotVersion` and `godotReleaseType` in `common/config/godot.properties`, the same values used for the Android library and iOS headers. Nothing else needs to change when you update Godot.
- **Editor cache:** the editor is downloaded once by `downloadGodotEditor` into `addon/godot-editor/<version>-<releaseType>/<platform>/` and reused on later runs. Set `godot.editor.dir` in `common/config/local.properties` to use another location (see [Local Configuration](#-local-configuration)). Delete the directory to force a fresh download.

#### Running integration tests

```bash
cd common
./gradlew :addon:runIntegrationTests
```

#### What the pipeline does

| Step | Gradle Task | Description |
|------|-------------|-------------|
| 1 | `downloadGodotEditor` | Downloads `Godot_v<version>-<releaseType>_<platform>.zip` from `godotengine/godot-builds` releases and extracts it. Skipped when the matching version is already cached. |
| 2 | `prepareIntegrationTestProject` | Generates the addon GDScript (`generateGDScript`, `generateSharedGDScript`, `installGmpMenu`, `copyAssets`) and assembles a Godot project in `addon/build/integration-test/project/` from `addon/src/test/integration/` plus the generated `addons/` folders. Also writes `expected_export.json`, with the values from the build configuration that the export plugins must use. The demo project is not used. |
| 3 | `runIntegrationTests` | Runs `godot --headless --import` so global classes are registered, and runs it once more if it fails, because Godot 4.8 sometimes crashes after the import. Then runs `res://runner/IntegrationTestRunner.gd` twice: normally for the suites in `tests/`, and with `--editor` for the suites in `tests/editor/`. The runner writes one JUnit XML file per suite; the task prints them with the shared TEST RESULTS table and fails the build if any test failed, Godot exited with an error, or the run took more than 10 minutes. |

Godot's import log is saved to `addon/build/integration-test/import.log`. If the import ran twice, the log has both runs.

#### Output

- **Test results XML:** `addon/build/test-results/integrationTest/TEST-<suite>.xml` (standard JUnit format)
- **Console:** one `PASS`/`FAIL` line per test, followed by the TEST RESULTS table

Errors and warnings that a test triggers on purpose (for example, a method called while the native plugin is missing) are printed by Godot as `ERROR:` or `WARNING:` lines with a backtrace. They are expected when the test passes.

#### Layout

```text
addon/src/test/integration/
├-- project.godot                    # Minimal project settings for the test project
├-- runner/
│   ├-- IntegrationTestRunner.gd     # Entry point: finds suites, runs tests, writes JUnit XML
│   ├-- IntegrationTest.gd           # Base class for test suites (assertions, expect_error)
│   └-- ErrorCollector.gd            # Captures engine errors so unexpected ones fail the test
└-- tests/
    ├-- test_gmp_shared_compatibility.gd         # Plugin works with the shared scripts of older releases
    ├-- test_plugin_template_api.gd              # Example: the plugin's own methods and signals
    ├-- test_plugin_template_loading.gd          # Addon files load without errors
    ├-- test_plugin_template_without_native.gd   # The node reports that the mobile plugin is missing
    └-- editor/                                  # Suites that run in the editor
        └-- test_plugin_template_export.gd       # Export plugins return what the build produces
```

`test_plugin_template_api.gd` belongs to the plugin. It's an example for the template's sample API: replace its tests with tests of your plugin's own methods and signals, and keep the file as it is when you sync the plugin with the template. The other suites only use the plugin's name and its generated files, so a sync can update them. The exception is a plugin whose node doesn't look up the native singleton in `_ready()` or logs another message when it's missing: it needs its own version of `test_ready_warns_about_missing_singleton()`.

#### Writing new integration tests

1. Add a file to `addon/src/test/integration/tests/` whose name ends in `.gd` (by convention `test_<topic>.gd`). Each file is one suite.
2. Make it `extends IntegrationTest` and add methods whose names start with `test_`. Tests may use `await`; optional `before_each()` / `after_each()` run around every test.
3. Run `./gradlew :addon:runIntegrationTests`.

```gdscript
extends IntegrationTest


func test_node_can_be_added_to_tree() -> void:
	var __node: PluginTemplate = PluginTemplate.new()
	tree.root.add_child(__node)
	await wait_frames()
	expect_warning("singleton not found")  # Expected: no native plugin on desktop
	assert_true(__node.is_inside_tree())
	__node.free()
```

Godot only creates some classes in the editor, such as `EditorExportPlugin`. Put suites that need them into `tests/editor/`, and add the `@tool` annotation above `extends IntegrationTest`.

Available helpers: `assert_true`, `assert_false`, `assert_eq`, `assert_not_null`, `expect_error(substring, count = 1)`, `expect_warning(substring, count = 1)`, `wait_frames(count = 1)` and the `tree` (`SceneTree`) property.

Every engine error logged during a test (including `push_error` and script errors) fails the test unless the test consumes it with `expect_error()`. Warnings (`push_warning`) don't fail a test; use `expect_warning()` to check that one was logged. Errors logged while a suite script is loading are reported as a failed `_load_suite` test case.

The suites in `tests/` run on a Godot editor build, like a project run from the editor. There the plugin node reports the missing mobile singleton as a warning; inside the editor it reports nothing, and exported builds report it as an error.

---

### Shared test reporting

Both platforms print their test summaries with shared code in `common/build-logic/src/main/java/TestReporting.kt`. Each platform build script reads its own results and passes them in:

| Shared API | Purpose |
|------------|---------|
| `SuiteResult` | Pass/fail/skip counts for one test suite. |
| `printTestResultsTable(suites, emptyNotice)` | Prints the TEST RESULTS table, or the `emptyNotice` lines when there are no results. Returns `true` if any test failed. |
| `failBuildIfTestsFailed(suites, dash)` | Throws a `GradleException` ("N test(s) failed ...") when any test failed. Call it after printing both tables. |
| `CoverageRow` | One CODE COVERAGE row: name, covered, total (missed and percentage are derived). |
| `printCoverageTable(nameHeader, rows, emptyNotice, headerNotes)` | Prints the CODE COVERAGE table with Covered / Missed / Total / Coverage columns. |

JUnit XML result files are read by `parseSuiteResults()` in `common/build-logic/src/main/java/JUnitResults.kt`, which is used by both the Android unit tests and the integration tests. The integration tests print only the TEST RESULTS table (no coverage).

Android fills the coverage table with one row per JaCoCo counter (`Metric` column: Instructions, Branches, Lines, Methods, Classes). iOS fills it with one row per build target (`Target` column, line coverage). To change how the tables look, edit `TestReporting.kt`. To change how results are read, edit the platform build script (`android/android-build.gradle.kts` or `ios/ios-build.gradle.kts`).

---

### Testing in the Demo App

Manual end-to-end testing via the demo Godot project:

1. **Install plugin to demo:**
   ```bash
   ./script/build.sh -D
   ```

2. **Open demo project:**
   ```bash
   cd demo
   godot project.godot
   ```

3. **Android — install and inspect logs:**

Run the demo project on an Android device or simulator directly from Godot editor or export to .apk and...

   ```bash
   # Export the demo as an .apk from the Godot editor, then install that file:
   adb install /path/to/exported/demo.apk
   adb logcat | grep -i PluginTemplate
   ```

4. **iOS — run from Xcode:**

Run the demo project on an iOS device or simulator directly from Godot editor or...

- export Xcode project
- open exported project with Xcode
- run on selected device or simulator (see [Running in the iOS Simulator](#running-in-the-ios-simulator))

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Creating Releases

### Full Multi-Platform Release

```bash
# Create all release archives
./script/build.sh -R
```

This creates:
- `release/PluginTemplatePlugin-Android-v*.zip`
- `release/PluginTemplatePlugin-iOS-v*.zip`
- `release/PluginTemplatePlugin-Multi-v*.zip` (combined)

The iOS and Multi archives contain the plugin for devices and for the iOS Simulator.

### Platform-Specific Releases

```bash
# Create all release archives
./script/build.sh -R

# Create only Android release archive
./script/build.sh -A

# Create only iOS release archive
./script/build.sh -I

# Create only multi-platform release archive
./script/build.sh -M
```

### Release Checklist

- [ ] Update version in `common/config/plugin.properties` (`pluginVersion`)
- [ ] Update versions in issue templates (`.github/ISSUE_TEMPLATE`)
- [ ] Run unit tests on both platforms (`./script/build.sh -t`)
- [ ] Test on both platforms (manual demo app verification)
- [ ] Merge all changes into `main` and close the milestone's issues (the release notes list them)
- [ ] Close GitHub milestone (its title must be the same as `pluginVersion`). This builds the head of `main` and creates a draft release with the archives and `gmp-release.json` (see [Draft Release on Milestone Close](#draft-release-on-milestone-close-release-on-milestoneyml))
- [ ] Review and publish the draft release (publishing tags the commit that was built)
- [ ] Post GitHub announcement
- [ ] Update Asset Store listing

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> GitHub Actions Workflows

This section describes each GitHub Actions workflow in `.github/workflows/`, covering what it does, when it runs, and which tools it relies on.

`android-ci.yml`, `integration-ci.yml` and `ios-ci.yml` also run after a merge to `main`, so their badges show the state of `main`. These runs also fill the caches of the Godot downloads and of Gradle. Pull requests can only use caches from `main` and their own earlier runs.

When you push to a pull request again, the workflows that check pull requests cancel their previous run on it. The style workflows use fixed tool versions; see [Developer Tools](#developer-tools-optional---required-for-format-checking).

---

### Add Issues to Project (`add-to-project.yml`)

**Trigger:** An issue is opened.

**Runner:** `ubuntu-latest`

**Permissions:** None. The workflow uses its own token instead of `GITHUB_TOKEN`, which can't write to organization projects.

**What it does:**

Adds the new issue to the organization project [GMP Feature and Bug Priorities](https://github.com/orgs/godot-mobile-plugins/projects/1) with [actions/add-to-project](https://github.com/actions/add-to-project). To give new items a status, turn on the built-in "Item added to project" workflow in the project.

The workflow needs an `ADD_TO_PROJECT_TOKEN` secret. Without it, for example in forks, the step is skipped and the run succeeds. To set it up for all plugin repositories, an owner of the organization:

1. Creates a [fine-grained personal access token](https://github.com/settings/personal-access-tokens/new) with the organization as the resource owner, access to the plugin repositories, the organization permission **Projects** (read and write) and the repository permission **Issues** (read-only).
2. Adds the token as an [organization secret](https://github.com/organizations/godot-mobile-plugins/settings/secrets/actions) named `ADD_TO_PROJECT_TOKEN`, and gives the plugin repositories access to it.

When the token expires, the runs fail until the secret has a new one.

To use another project, change `project-url` in the workflow.

**Steps summary:**

| Step | Description |
|------|-------------|
| Add issue to project | Adds the issue to the project; skipped when `ADD_TO_PROJECT_TOKEN` isn't set |

---

### Android CI (`android-ci.yml`)

**Trigger:** Pull requests targeting `main` and pushes to `main` that touch any of the following paths:

- `common/**`
- `android/config/**`
- `android/src/**`
- `android/**/*.gradle.kts`
- `.github/workflows/android-ci.yml`

**Runner:** `ubuntu-22.04`

**Purpose:**

Check that the Android plugin builds and passes its unit tests after each PR submission.

**What it does:**

Builds a debug Android AAR with the `buildAndroidDebug` Gradle task, then runs the unit tests with `:android:printTestSummary`, which prints the TEST RESULTS and CODE COVERAGE tables. The JUnit XML results are uploaded as the `android-test-results` artifact even when tests fail, and the job then fails if any test failed. After the tests, Android Lint checks the library with `:android:lintDebug`, and the job fails if it finds errors. The job is stopped after 30 minutes.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up JDK | Installs Temurin JDK 17 |
| Setup Android SDK | Installs the Android SDK via `android-actions/setup-android` |
| Cache Godot Android library | Caches `android/libs` until `common/config/godot.properties` changes |
| Make Gradle wrapper executable | `chmod +x common/gradlew` |
| Build Android debug | Runs `./gradlew buildAndroidDebug` from `common/` |
| Run Android unit tests | Runs `./gradlew :android:printTestSummary` from `common/` (continues on error) |
| Upload Android test results | Uploads `android/build/test-results/testDebugUnitTest/` |
| Run Android Lint | Runs `./gradlew :android:lintDebug` from `common/` |
| Fail job if tests failed | Re-fails the job after the upload |

---

### Android Code Style (`android-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `android/src/**/*.java`
- `android/src/**/*.kt`
- `android/src/**/*.xml`
- `.editorconfig`
- `.github/config/checkstyle.xml`
- `.github/config/prettier.xml.json`
- `.github/actions/install-ec/**`
- `.github/actions/install-ktlint/**`
- `.github/actions/install-node/**`
- `common/gradle/libs.versions.toml`
- `.github/workflows/android-style.yml`

**Runner:** `ubuntu-22.04`

**What it does:**

Enforces code style on all Android source files. Four independent checks are run in sequence:

1. **ktlint** — validates Kotlin source files against the project's ktlint rules, except files whose names end in `Plugin.kt`.
2. **Checkstyle** — validates Java source files using the project's Checkstyle configuration at `.github/config/checkstyle.xml`. Checkstyle is downloaded directly from its GitHub releases.
3. **Prettier + XML plugin** — validates Android XML resource files using Prettier with the `@prettier/plugin-xml` plugin, configured by `.github/config/prettier.xml.json`.
4. **editorconfig-checker** — verifies that all `.java`, `.kt`, and `.xml` files comply with the repository's EditorConfig rules (final newlines, no trailing whitespace).

The versions of Checkstyle, Prettier and the XML plugin come from `common/gradle/libs.versions.toml`, which the Gradle tasks use too.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up Java | Installs Temurin JDK 21 |
| Install ktlint | Uses the shared `.github/actions/install-ktlint` composite action |
| Run ktlint | Lints `android/src/**/*.kt`, except `*Plugin.kt` |
| Read tool versions | Reads the Checkstyle, Prettier and XML plugin versions from `common/gradle/libs.versions.toml` |
| Run Checkstyle | Downloads and runs Checkstyle against `android/src` |
| Install Node | Uses the shared `.github/actions/install-node` composite action |
| Install Prettier and XML plugin | Installs both with `npm install --save-dev` |
| Check XML formatting | Runs `npx prettier --check` on `android/src/**/*.xml` |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Verify EditorConfig | Runs `editorconfig-checker` on all `.java`, `.kt`, and `.xml` files under `android/src` |

---

### Auto Label Issues (`auto-label-issues.yml`)

**Trigger:** An issue is opened.

**Runner:** `ubuntu-latest`

**Permissions:** `issues: write`, `contents: read`

**What it does:**

Sends the title and body of the new issue to Google's Gemini API, together with the labels and descriptions in `.github/config/labels.yml`, and applies the labels that Gemini selects. Temporary API errors are retried, first with the primary model and then with a fallback model. If both fail, the issue stays unlabeled and the run ends with a warning.

The workflow needs a `GEMINI_API_KEY` repository secret. Without it, the issue stays unlabeled and the run ends with a notice.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up Python | Installs Python 3.x |
| Install Dependencies | Installs `pyyaml` and `google-genai` with pip |
| Load Labels Configuration | Reads the label names and descriptions from `.github/config/labels.yml` |
| Analyze Issue with Gemini | Asks Gemini to choose from these labels; selects none when `GEMINI_API_KEY` isn't set |
| Apply Labels to Issue | Runs `gh issue edit --add-label`; skipped when no labels were selected |

---

### GDScript Code Style (`gdscript-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `addon/src/**/*.gd`
- `demo/**/*.gd`
- `.editorconfig`
- `.github/config/.gdformatrc`
- `.github/actions/install-ec/**`
- `.github/workflows/gdscript-style.yml`

**Runner:** `ubuntu-22.04`

**What it does:**

Validates GDScript formatting across the addon and demo directories using two tools:

1. **gdformat** (from [gdtoolkit](https://github.com/Scony/godot-gdscript-toolkit)) — checks formatting compliance with `--check` (dry run). The `.gdformatrc` configuration file is copied from `.github/config/` to the working directory before checking. Files whose names end in `Plugin.gd` are excluded in the addon, and files under `demo/addons/` in the demo.
2. **editorconfig-checker** — verifies final newlines and no trailing whitespace on all `.gd` files (only `demo/addons/` is excluded).

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Install gdtoolkit | Creates a Python venv at `/opt/gdtoolkit`, installs `gdtoolkit`, adds it to `$GITHUB_PATH` |
| Verify Formatting | Copies `.gdformatrc`, runs `gdformat --check` on addon and demo `.gd` files |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Verify EditorConfig | Runs `editorconfig-checker` on all `.gd` files in addon and demo |

---

### Gradle Kotlin DSL Style (`gradle-kts-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `**/*.gradle.kts`
- `common/build-logic/**/*.kt`
- `.editorconfig`
- `.github/actions/install-ec/**`
- `.github/actions/install-ktlint/**`
- `.github/workflows/gradle-kts-style.yml`

**Runner:** `ubuntu-22.04`

**What it does:**

Validates formatting of all Gradle Kotlin DSL build files and of the Kotlin files in `common/build-logic/` using two tools:

1. **ktlint** — checks all `*.gradle.kts` files in the repository and the `*.kt` files in `common/build-logic/`.
2. **editorconfig-checker** — verifies final newlines and no trailing whitespace on the same set of files.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up JDK | Installs Temurin JDK 17 |
| Install ktlint | Uses the shared `.github/actions/install-ktlint` composite action |
| Run ktlint | Runs `ktlint` on all `*.gradle.kts` files and on `common/build-logic/**/*.kt` |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Verify EditorConfig | Runs `editorconfig-checker` on the same set of files |

---

### Gradle Wrapper (`gradle-wrapper.yml`)

**Trigger:** All pull requests targeting `main` and all pushes to `main`.

**Runner:** `ubuntu-22.04`

**What it does:**

Checks that `gradle-wrapper.jar` is an official Gradle file, with [gradle/actions/wrapper-validation](https://github.com/gradle/actions/tree/main/wrapper-validation). Every build runs this file, and changes to it can't be reviewed in a pull request.

The Gradle distribution that the wrapper downloads is checked too: `distributionSha256Sum` in `common/gradle/wrapper/gradle-wrapper.properties` has its [official checksum](https://gradle.org/release-checksums/). When you update Gradle, change the checksum together with `distributionUrl`.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Validate gradle-wrapper.jar | Compares the file's checksum with those of the official Gradle releases |

---

### Integration CI (`integration-ci.yml`)

**Trigger:** Pull requests targeting `main` and pushes to `main` that touch any of the following paths:

- `common/**`
- `addon/config/**`
- `addon/src/**`
- `addon/**/*.gradle.kts`
- `ios/config/**`
- `.github/workflows/integration-ci.yml`

**Runner:** `ubuntu-22.04`

**Purpose:**

Run the headless Godot integration tests for the plugin's GDScript side after each PR submission.

**What it does:**

Runs `./gradlew :addon:runIntegrationTests` from `common/`, which downloads the Godot editor for the configured Godot version, runs the tests headless and prints the TEST RESULTS table. The JUnit XML results are uploaded as the `integration-test-results` artifact even when tests fail, and the job then fails if any test failed. A run of the tests is stopped after 10 minutes, for example when a test never finishes, and the job after 20 minutes. The step is skipped (and the job passes) when `integrationTests.enabled` is not `true`.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up JDK | Installs Temurin JDK 17 |
| Cache Godot editor | Caches `addon/godot-editor` until `common/config/godot.properties` changes |
| Make Gradle wrapper executable | `chmod +x common/gradlew` |
| Run integration tests | Runs `./gradlew :addon:runIntegrationTests` (continues on error) |
| Upload integration test results | Uploads `addon/build/test-results/integrationTest/` |
| Fail job if tests failed | Re-fails the job after the upload |

---

### iOS CI (`ios-ci.yml`)

**Trigger:** Pull requests targeting `main` and pushes to `main` that touch any of the following paths:

- `common/**`
- `ios/config/**`
- `ios/src/**`
- `ios/**/*.gradle.kts`
- `ios/*.xcodeproj/**`
- `script/spm_manager.rb`
- `.github/workflows/ios-ci.yml`

**Runner:** `macos-latest`

**Purpose:**

Check that the iOS plugin builds and passes its unit tests after each PR submission.

**What it does:**

Builds a debug iOS xcframework with the `buildiOSDebug` Gradle task, then runs the unit tests in an iOS simulator with `:ios:testiOS`. Both tasks download the Godot files they need (see [Build Process Explained](#build-process-explained) and [iOS Unit Tests](#ios-unit-tests)). The test results are uploaded as the `ios-test-results` artifact even when tests fail, and the job then fails if any test failed. The job is stopped after 60 minutes.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Set up JDK | Installs Temurin JDK 17 |
| Cache Godot headers and simulator library | Caches `ios/godot` until `common/config/godot.properties` changes |
| Make Gradle wrapper executable | `chmod +x common/gradlew` |
| Build iOS debug | Runs `./gradlew buildiOSDebug` from `common/` |
| Run iOS unit tests | Runs `./gradlew :ios:testiOS` from `common/` (continues on error) |
| Upload iOS test results | Uploads `ios/build/TestResults/` |
| Fail job if tests failed | Re-fails the job after the upload |

---

### iOS Code Style (`ios-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `ios/src/**/*.m`
- `ios/src/**/*.mm`
- `ios/src/**/*.h`
- `ios/src/**/*.swift`
- `.editorconfig`
- `.github/config/.clang-format`
- `.github/config/.swiftlint.yml`
- `.github/actions/install-ec/**`
- `.github/workflows/ios-style.yml`

**Runner:** `macos-latest`

**What it does:**

Validates code style on all iOS source files. Three independent checks are run:

1. **SwiftLint** — lints Swift files under `ios/src/` using the configuration at `.github/config/.swiftlint.yml`. Output is formatted for GitHub Actions annotations.
2. **clang-format** — performs a dry-run check (`--dry-run --Werror`) on all Objective-C and Objective-C++ files (`.m`, `.mm`, `.h`) using the style rules in `.github/config/.clang-format`.
3. **editorconfig-checker** — verifies final newlines and no trailing whitespace on all `.m`, `.mm`, `.h`, and `.swift` files.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Install SwiftLint | Downloads the SwiftLint binary and adds it to `$GITHUB_PATH` |
| Install clang-format | Installs `clang-format` with pip in a Python venv and adds it to `$GITHUB_PATH` |
| Run SwiftLint | Runs `swiftlint lint` on all `*.swift` files under `ios/src` |
| Run clang-format check | Runs `clang-format --dry-run --Werror` on all `.m`, `.mm`, `.h` files under `ios/src` |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Verify EditorConfig | Runs `editorconfig-checker` on all iOS source files |

---

### Sync Labels (`label-sync.yml`)

**Trigger:** Pushes to `main` that touch any of the following paths:

- `.github/config/labels.yml`

**Runner:** `ubuntu-latest`

**Permissions:** `issues: write`

**What it does:**

Makes the repository's labels match `.github/config/labels.yml` using [EndBug/label-sync](https://github.com/EndBug/label-sync). Labels that aren't in the file are **deleted**, so add new labels to the file instead of creating them on GitHub.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out `.github/config/labels.yml` |
| Label Sync | Creates, updates and deletes labels to match the file |

---

### Properties File Style (`properties-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `**/*.properties`
- `.editorconfig`
- `.github/actions/install-ec/**`
- `.github/workflows/properties-style.yml`

**Runner:** `ubuntu-22.04`

**What it does:**

Validates that all `.properties` files in the repository comply with the repository's EditorConfig rules (final newlines and no trailing whitespace) using **editorconfig-checker**.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Validate properties formatting | Runs `editorconfig-checker` on all `*.properties` files |

---

### Draft Release on Milestone Close (`release-on-milestone.yml`)

**Trigger:** Either of the following:

- A milestone is closed. Its title is used as the version.
- The workflow is started manually, with the version as input (for example `1.0`).

**Runner:** `macos-latest`

**Permissions:** `contents: write`

**What it does:**

Builds the release archives of the plugin and creates a draft GitHub release for them. The job is stopped after 90 minutes. The run fails if the version isn't the same as `pluginVersion` in `common/config/plugin.properties`. The job is skipped in template repositories, such as this one, and runs in the plugins created from them.

The draft release has the tag `v<version>`, the three archives and `gmp-release.json`, which tells the [GMP Menu](#gmp-menu) catalog which Godot version and platforms the release supports. Its notes list the closed issues of the milestone. GitHub creates the tag when you publish the draft, on the commit that the archives were built from.

If workflow files on `main` changed after the commit that is being released, GitHub doesn't let the workflow create the release, and the run fails with an error that says so. Start the workflow manually on `main` then.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository with its full history |
| Read plugin config | Reads the plugin name and version and the Godot version from `common/config/` |
| Validate plugin version matches milestone or input | Fails if `pluginVersion` is a different version |
| Set up JDK | Installs Temurin JDK 17 |
| Grant execute permission for Gradle wrapper | `chmod +x common/gradlew` |
| Setup Android SDK | Installs the Android SDK via `android-actions/setup-android` |
| Run createArchives | Runs `./gradlew createArchives` from `common/` |
| Locate release archives | Finds the Android, iOS and Multi archives in `release/` |
| Write gmp-release.json | Writes the version, minimum Godot version and platforms to `release/gmp-release.json` |
| Create draft release | Runs `gh release create --draft` with the archives and `gmp-release.json` |

---

### Script Code Style (`script-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `**/*.sh`
- `script/**/*.rb`
- `.editorconfig`
- `.github/config/.rubocop.yml`
- `.github/actions/install-ec/**`
- `.github/workflows/script-style.yml`

**Runner:** `ubuntu-22.04`

**What it does:**

Validates coding style for all shell scripts in the repository and the Ruby scripts under `script/`. Three tools are run in sequence:

1. **ShellCheck** — static analysis for shell scripts (`*.sh`). Downloaded as a pre-built binary.
2. **RuboCop** — lints Ruby scripts using the configuration at `.github/config/.rubocop.yml`.
3. **editorconfig-checker** — verifies final newlines and no trailing whitespace on all `.sh` and `.rb` files.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Install ShellCheck | Downloads the ShellCheck binary and adds it to `$GITHUB_PATH` |
| Run ShellCheck | Runs `shellcheck` on all `*.sh` files |
| Set up Ruby | Installs Ruby 3.2 via `ruby/setup-ruby` |
| Install RuboCop | Installs `rubocop` with `gem install` |
| Run RuboCop | Runs `rubocop --config .github/config/.rubocop.yml script` |
| Install editorconfig-checker | Uses the shared `.github/actions/install-ec` composite action |
| Verify EditorConfig | Runs `editorconfig-checker` on all `.sh` and `.rb` files |

---

### YAML Style (`yaml-style.yml`)

**Trigger:** Pull requests targeting `main` that touch any of the following paths:

- `.github/**/*.yml`
- `.github/**/*.yaml`

**Runner:** `ubuntu-latest`

**What it does:**

Checks the YAML files under `.github/`, including the workflows, composite actions and issue forms, using two tools:

1. **yamllint** — checks the style of all YAML files using the configuration at `.github/config/.yamllint.yml`.
2. **actionlint** — checks the workflows for errors, such as invalid syntax or expressions.

**Steps summary:**

| Step | Description |
|------|-------------|
| Checkout | Checks out the repository |
| Install Linting Tools | Installs `yamllint` with pip in a Python venv, downloads `actionlint` and adds both to `$GITHUB_PATH` |
| Check YAML Style (yamllint) | Runs `yamllint .github/ --config-file .github/config/.yamllint.yml` |
| Validate Actions Syntax (actionlint) | Runs `actionlint` from the repository root |

---

### Shared Composite Actions

Several workflows reference local composite actions under `.github/actions/` rather than repeating installation steps inline:

| Action | Used by |
|--------|---------|
| `install-node` | `android-style` |
| `install-ktlint` | `android-style`, `gradle-kts-style` |
| `install-ec` | `android-style`, `gdscript-style`, `gradle-kts-style`, `ios-style`, `properties-style`, `script-style` |

`install-node` installs Node.js 24. When the workflows run locally with [act](https://github.com/nektos/act), it downloads Node.js directly instead of using `actions/setup-node`.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Installation

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Installing to Demo App

```bash
# Install both platforms
./script/build.sh -D

# Uninstall
./script/build.sh -d
```

### <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="20"> Installing to Your Project

```bash
# Using install script
./script/install.sh -t /path/to/your/project -z /path/to/release-archive.zip

# Example
./script/install.sh -t ~/MyGame -z release/PluginTemplatePlugin-Multi-v1.0.zip
```

The target is the directory that contains `project.godot`. The script copies the contents of the archive's `res/` directory into it, so the plugin ends up in `addons/` and, for iOS, in `ios/plugins/`. Existing files are overwritten, and other files in the project are left alone.

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Troubleshooting

### Common Build Issues

#### Android

**Problem:** Gradle version mismatch
```bash
# Solution: Use Gradle wrapper
cd common
./gradlew --version
./gradlew clean build
```

**Problem:** Build fails with "SDK location not found"
```bash
# Solution: set ANDROID_HOME, or set sdk.dir in common/local.properties.
# sdk.dir has no effect in common/config/local.properties.
echo "sdk.dir=/path/to/your/android-sdk" >> common/local.properties
```

**Problem:** Dependency resolution failures
```bash
# Solution: Clear Gradle cache
rm -rf ~/.gradle/caches/
./gradlew clean build --refresh-dependencies
```

#### iOS

**Problem:** SPM package resolution fails
```bash
# Solution: Clear SPM cache and re-resolve
./script/build_ios.sh -pP
```

**Problem:** Xcode build fails
```bash
# Solution: Clean derived data and rebuild
rm -rf ios/build/DerivedData
./script/build_ios.sh -cb
```

**Problem:** Godot version mismatch (headers directory contains the wrong version)
```bash
# The GODOT_VERSION file in the headers directory must match
# <godotVersion>-<godotReleaseType> from common/config/godot.properties.
# Solution: remove the existing headers directory and re-download
./script/build_ios.sh -gG
```

**Problem:** Build cannot find Godot headers after setting a custom `godot.dir`
```bash
# Verify the path is set correctly in common/config/local.properties:
#   godot.dir=/your/custom/path
# Then download the headers into that directory:
./script/build_ios.sh -G
```

**Problem:** Build fails with "swift_version not configured"
```bash
# Solution: add swift_version to ios/config/ios.properties, e.g.:
#   swift_version=5.9
# Then retry the build.
```

**Problem:** "No such module" errors
```bash
# Solution: Ensure packages are added and resolved
./script/build_ios.sh -pP
```

**Problem:** `xcodeproj` gem missing (Ruby gem required for SPM management)
```bash
# Solution: install the gem manually
gem install xcodeproj --user-install
# The build system will also install it automatically if Ruby is available.
```

**Problem:** `No available simulator matches test_platform=…` when running tests
```bash
# bootiOSSimulator matches test_platform, test_destination_name and test_os from
# ios/config/ios.properties against available simulators. Solution: list available
# simulators and update these properties to match an installed device:
xcrun simctl list devices available
```

#### Gradle / IDE

**Problem:** `build-logic` tasks rerun on every build (never `UP-TO-DATE`), or fail intermittently with missing generated files
```bash
# Cause: the IDE (e.g. VS Code Java extension) imports common/build-logic as a separate
# Gradle project, builds it with its own Gradle version, and writes to the same build/
# directory. Each build then deletes the other's outputs as stale.
# Confirm: run `./gradlew help --info` twice from common/ and look for
#   "Deleting stale output file" and "Output property ... has been removed".
# Solution (VS Code): exclude build-logic from Java project import in .vscode/settings.json:
#   "java.import.exclusions": ["**/node_modules/**", "**/.metadata/**",
#     "**/archetype-resources/**", "**/META-INF/maven/**", "**/common/build-logic/**"]
# Then close the IDE and remove the stale IDE-generated output:
rm -rf common/build-logic/bin common/build-logic/build common/build-logic/.gradle
```

#### Tests

**Problem:** Android tests fail with `ClassNotFoundException` for JUnit
```bash
# Solution: ensure the test runtime launcher is on the classpath.
# Check that common/gradle/libs.versions.toml includes:
#   test-runtime-junit-platform-launcher = { module = "org.junit.platform:junit-platform-launcher", ... }
# and that android-build.gradle.kts adds it as testRuntimeOnly.
```

**Problem:** Android coverage report is empty after test run
```bash
# Solution: testDebugUnitTest must run before createDebugUnitTestCoverageReport.
# Use printTestSummary (which sequences them correctly) rather than running
# createDebugUnitTestCoverageReport in isolation.
```

**Problem:** iOS tests fail with "scheme not found" error
```bash
# The scheme file must exist at:
#   ios/plugin.xcodeproj/xcshareddata/xcschemes/plugin_template_plugin_tests.xcscheme
# and the test target must be listed in the targets array of project.pbxproj.
# Verify both are present:
find ios/plugin.xcodeproj -name "plugin_template_plugin_tests.xcscheme"
grep "plugin_template_plugin_tests" ios/plugin.xcodeproj/project.pbxproj
```

**Problem:** iOS tests fail with "module not found" or linker errors
```bash
# The test target links against libplugin_template_plugin.a.
# Ensure the main target was built before running tests:
./script/build_ios.sh -b   # build first
./script/build_ios.sh -t   # then test
```

**Problem:** iOS tests fail with Godot engine symbol errors (memnew, Engine::get_singleton)
```bash
# Tests that exercise PluginTemplatePlugin (the Godot Object subclass) or the
# bootstrap init/deinit functions require the Godot engine, which is not
# available in the XCTest host. Move those tests to GDScript integration tests.
```

**Problem:** `printTestSummaryiOS` reports "No xcresult bundle found"
```bash
# testiOS didn't produce a result bundle - usually because plugin.xcodeproj/
# project.xcworkspace is missing, or bootiOSSimulator failed to boot a
# simulator. Verify the simulator exists, then re-run:
xcrun simctl list devices available
./script/build_ios.sh -t
```

### Getting Help

- Check existing [GitHub Issues](https://github.com/godot-mobile-plugins/godot-plugin-template/issues)
- Check existing [GitHub Discussions](https://github.com/godot-mobile-plugins/godot-plugin-template/discussions)
- Review [Godot documentation](https://docs.godotengine.org/)

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Contributing Guidelines

### Code Style

- **GDScript:** Follow [GDScript style guide](https://docs.godotengine.org/en/stable/tutorials/scripting/gdscript/gdscript_styleguide.html)
- **Java:** Follow [Google Java style guide](https://google.github.io/styleguide/javaguide.html)
- **Kotlin:** Follow [Android Kotlin style guide](https://developer.android.com/kotlin/style-guide)
- **Objective-C:** Follow [Google Objective-C style guide](https://google.github.io/styleguide/objcguide.html)
- **Swift:** Follow [Swift style guide](https://www.swift.org/documentation/api-design-guidelines/)
- **Ruby:** Follow [Ruby style guide](https://rubystyle.guide/) (used in `script/spm_manager.rb`)
- **Shell:** Follow [Google Shell style guide](https://google.github.io/styleguide/shellguide.html); all scripts are checked with `shellcheck`

### Commit Messages

Start with one line in the past tense that says what the change did, without a type prefix. Add details in the body if they're needed. For example:

```
Added donation prompts to the forms and README
Fixed release notes listing at most 30 of the milestone's issues
Made Android unit test tasks fail when a test fails
```

Write pull request titles the same way. Pull requests are squashed into a single commit when they're merged.

### Pull Request Process

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Make your changes
4. Test on both platforms
5. Commit with descriptive messages
6. Push to your fork
7. Open a Pull Request with:
   - Clear description of changes
   - Related issue numbers
   - Testing performed
   - Screenshots (if UI changes)

### Reporting Issues

Include:
- Plugin version
- Godot version
- Platform (Android/iOS)
- Device/OS version
- Steps to reproduce
- Expected vs actual behavior
- Relevant logs

---

## <img src="https://raw.githubusercontent.com/godot-mobile-plugins/godot-plugin-template/main/addon/src/main/icon.png" width="24"> Additional Resources

- [Godot Engine Documentation](https://docs.godotengine.org/)
- [Android Developer Documentation](https://developer.android.com/)
- [iOS Developer Documentation](https://developer.apple.com/documentation/)
- [Gradle Documentation](https://docs.gradle.org/)
