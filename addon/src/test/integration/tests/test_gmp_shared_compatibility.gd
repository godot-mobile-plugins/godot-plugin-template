#
# Copyright (c) 2026-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
#

# Checks that the plugin works with the shared scripts of every released GMP plugin.
#
# All GMP plugins install their shared scripts into addons/GMPShared/, so installing an older
# release of another plugin can replace them with older versions. A script that calls a shared
# function missing from that version doesn't compile, which stops the whole plugin from loading.
# Plugins must therefore only use what every released version has (RELEASED_API).
#
# This suite is the same in every plugin. Don't add functions to RELEASED_API: releases without
# them stay available. See "Shared scripts" in docs/CONTRIBUTING.md.
extends IntegrationTest

const ADDONS_DIR: String = "res://addons"
const SHARED_DIR: String = "res://addons/GMPShared"

# Functions and constants of the shared scripts in their first release (template v7)
const RELEASED_API: Dictionary = {
	"GmpLogger":
	{
		"functions":
		[
			"static log_error(String) -> Nil",
			"static log_warn(String) -> Nil",
			"static log_info(String) -> Nil",
		],
		"constants": [],
	},
	"SpmDependency":
	{
		"functions":
		[
			"_init(Dictionary = default) -> Nil",
			"get_url() -> String",
			"set_url(String) -> Nil",
			"get_version() -> String",
			"set_version(String) -> Nil",
			"get_products() -> Array",
			"set_products(Array) -> Nil",
			"format_to_string() -> String",
		],
		"constants": ["URL_PROPERTY", "VERSION_PROPERTY", "PRODUCTS_PROPERTY"],
	},
}


func test_shared_scripts_keep_released_api() -> void:
	for __class in RELEASED_API:
		var __script: GDScript = load(SHARED_DIR.path_join("%s.gd" % __class))
		assert_not_null(__script, "%s.gd must load" % __class)
		if __script == null:
			continue

		var __functions: PackedStringArray = _get_functions(__script)
		for __function in RELEASED_API[__class]["functions"]:
			assert_true(__function in __functions, "Released plugins need %s: %s" % [__class, __function])
		for __constant in RELEASED_API[__class]["constants"]:
			assert_true(
				__script.get_script_constant_map().has(__constant),
				"Released plugins need %s.%s" % [__class, __constant]
			)


# Calls on SpmDependency objects can't be told apart from calls on other objects, so the next
# test can't find calls to new functions. That's why this script must not get any.
func test_spm_dependency_has_no_new_functions() -> void:
	for __function in _get_functions(load(SHARED_DIR.path_join("SpmDependency.gd"))):
		assert_true(
			__function in RELEASED_API["SpmDependency"]["functions"],
			"SpmDependency must not get new or changed functions: %s" % __function
		)


func test_addon_scripts_use_only_released_api() -> void:
	for __class in RELEASED_API:
		var __allowed: PackedStringArray = ["new"]
		__allowed.append_array(RELEASED_API[__class]["constants"])
		for __function in RELEASED_API[__class]["functions"]:
			__allowed.append(__function.trim_prefix("static ").get_slice("(", 0))

		var __regex: RegEx = RegEx.create_from_string("\\b%s\\s*\\.\\s*(\\w+)" % __class)
		for __file in _list_addon_scripts(ADDONS_DIR):
			var __lines: PackedStringArray = FileAccess.get_file_as_string(__file).split("\n")
			for __i in __lines.size():
				if __lines[__i].strip_edges().begins_with("#"):
					continue
				for __match in __regex.search_all(__lines[__i]):
					assert_true(
						__match.get_string(1) in __allowed,
						(
							"%s:%d uses %s.%s, which older GMP plugin releases don't have"
							% [__file, __i + 1, __class, __match.get_string(1)]
						)
					)


# Describes each function like "static log_error(String) -> Nil"
func _get_functions(a_script: GDScript) -> PackedStringArray:
	var __functions: PackedStringArray = []
	for __method in a_script.get_script_method_list():
		var __first_default: int = __method.args.size() - __method.default_args.size()
		var __args: PackedStringArray = []
		for __i in __method.args.size():
			var __suffix: String = " = default" if __i >= __first_default else ""
			__args.append(type_string(__method.args[__i].type) + __suffix)
		var __prefix: String = "static " if __method.flags & METHOD_FLAG_STATIC else ""
		var __return_type: String = type_string(__method.return.type)
		__functions.append("%s%s(%s) -> %s" % [__prefix, __method.name, ", ".join(__args), __return_type])
	return __functions


func _list_addon_scripts(a_dir: String) -> PackedStringArray:
	var __files: PackedStringArray = []
	if a_dir == SHARED_DIR:
		return __files
	for __file in DirAccess.get_files_at(a_dir):
		if __file.get_extension() == "gd":
			__files.append(a_dir.path_join(__file))
	for __sub_dir in DirAccess.get_directories_at(a_dir):
		__files.append_array(_list_addon_scripts(a_dir.path_join(__sub_dir)))
	return __files
