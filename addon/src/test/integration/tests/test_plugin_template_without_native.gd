#
# Copyright (c) 2026-present https://github.com/<<GitHubUsername>>
#

# Checks that the PluginTemplate node reports when the mobile (Android/iOS) part of the plugin is
# missing, as on a desktop build. The tests run on a Godot editor build, like a project run from the
# editor, so the missing singleton is reported as a warning; exported builds report it as an error.
#
# This suite only uses the names of the node and the singleton, so a sync with the template can update
# it. Only change it if your node doesn't look up the singleton in _ready() or logs another message.
# Tests of the plugin's own methods and signals go into test_plugin_template_api.gd.
extends IntegrationTest

const SINGLETON_NAME: String = "PluginTemplatePlugin"

var _node: PluginTemplate


func before_each() -> void:
	_node = PluginTemplate.new()


func after_each() -> void:
	if is_instance_valid(_node):
		_node.free()
	_node = null


func test_native_singleton_is_not_available() -> void:
	assert_false(Engine.has_singleton(SINGLETON_NAME), "no native plugin is expected in headless desktop Godot")


func test_ready_warns_about_missing_singleton() -> void:
	tree.root.add_child(_node)
	await wait_frames()
	expect_warning("%s singleton not found" % SINGLETON_NAME)
