#
# Copyright (c) 2026-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
#

class_name GmpLogger extends Object


static func log_error(a_description: String) -> void:
	push_error("%s" % [a_description])


static func log_warn(a_description: String) -> void:
	push_warning("%s" % [a_description])


static func log_info(a_description: String) -> void:
	print_rich("[color=lime]INFO: %s[/color]" % [a_description])


# Plugins must not call the functions below. An older GMP plugin release can replace this script
# with a version that doesn't have them, and scripts that call them then fail to compile.
# They are kept for the plugin releases that already use them.


static func error(a_plugin_name: String, a_description: String) -> void:
	log_error("%s: %s" % [a_plugin_name, a_description])


static func warn(a_plugin_name: String, a_description: String) -> void:
	log_warn("%s: %s" % [a_plugin_name, a_description])


static func info(a_plugin_name: String, a_description: String) -> void:
	log_info("%s: %s" % [a_plugin_name, a_description])
