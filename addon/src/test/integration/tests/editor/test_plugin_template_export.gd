#
# Copyright (c) 2026-present https://github.com/<<GitHubUsername>>
#

# Checks what the plugin adds to Android and iOS exports. A mistake there would otherwise only show
# up when someone exports an app.
#
# The expected values are in expected_export.json, which the prepareIntegrationTestProject Gradle
# task writes from the configuration of the build. _export_begin() isn't covered, because it needs
# a running export.
@tool
extends IntegrationTest

const PLUGIN_NAME: String = "PluginTemplatePlugin"
const PLUGIN_SCRIPT: String = "res://addons/PluginTemplatePlugin/PluginTemplatePlugin.gd"
const EXPECTED_EXPORT_FILE: String = "res://expected_export.json"

var _constants: Dictionary
var _expected: Dictionary


func before_each() -> void:
	_constants = (load(PLUGIN_SCRIPT) as GDScript).get_script_constant_map()
	_expected = JSON.parse_string(FileAccess.get_file_as_string(EXPECTED_EXPORT_FILE))


func test_export_plugins_have_plugin_name() -> void:
	assert_eq(_constants["AndroidExportPlugin"].new()._get_name(), PLUGIN_NAME)
	assert_eq(_constants["IosExportPlugin"].new()._get_name(), PLUGIN_NAME)


func test_android_libraries_are_where_the_build_puts_them() -> void:
	var __plugin: EditorExportPlugin = _constants["AndroidExportPlugin"].new()
	var __libraries: Dictionary = _expected["android_libraries"]
	assert_eq(Array(__plugin._get_android_libraries(null, true)), [__libraries["debug"]])
	assert_eq(Array(__plugin._get_android_libraries(null, false)), [__libraries["release"]])


func test_android_dependencies_are_returned() -> void:
	var __plugin: EditorExportPlugin = _constants["AndroidExportPlugin"].new()
	var __dependencies: Array = _constants["ANDROID_DEPENDENCIES"]
	assert_eq(Array(__plugin._get_android_dependencies(null, true)), __dependencies)
	assert_eq(Array(__plugin._get_android_dependencies(null, false)), __dependencies)


func test_constants_match_the_build_configuration() -> void:
	for __name: String in _expected["constants"]:
		# The conversion to JSON and back makes the keys of the SPM dependencies comparable
		var __value: Variant = JSON.parse_string(JSON.stringify(_constants.get(__name)))
		assert_eq(__value, _expected["constants"][__name], "Wrong value in %s" % __name)
