#
# Copyright (c) 2026-present https://github.com/<<GitHubUsername>>
#

# EXAMPLE: replace these tests with tests of your plugin's own methods and signals. This file belongs
# to the plugin, so keep it as it is when you sync the plugin with the template.
#
# Checks the methods and signals of the PluginTemplate node without the mobile (Android/iOS) part of
# the plugin: the methods must fail safely.
extends IntegrationTest

const SINGLETON_NAME: String = "PluginTemplatePlugin"

var _node: PluginTemplate


func before_each() -> void:
	_node = PluginTemplate.new()


func after_each() -> void:
	if is_instance_valid(_node):
		_node.free()
	_node = null


func test_get_plugin_template_returns_empty_array() -> void:
	tree.root.add_child(_node)
	await wait_frames()
	expect_warning("singleton not found")
	assert_eq(_node.get_plugin_template(), [])
	expect_error("%s plugin not initialized" % SINGLETON_NAME)


func test_application_resumed_retries_singleton_lookup() -> void:
	tree.root.add_child(_node)
	await wait_frames()
	expect_warning("singleton not found")
	_node.notification(Node.NOTIFICATION_APPLICATION_RESUMED)
	expect_warning("%s singleton not found on this platform!" % SINGLETON_NAME)


func test_template_ready_signal_is_declared() -> void:
	assert_true(_node.has_signal("template_ready"), "template_ready signal must exist")
	var __args: Array = []
	for __signal in _node.get_signal_list():
		if __signal.name == "template_ready":
			__args = __signal.args
	assert_eq(__args.size(), 1, "template_ready must have one argument")
	if __args.size() == 1:
		assert_eq(__args[0].type, TYPE_DICTIONARY, "template_ready argument must be a Dictionary")
