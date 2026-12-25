#!/bin/bash
#
# Copyright (c) 2024-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
#

set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

target_directory=""
zip_file_path=""


function display_help()
{
	echo
	"$SCRIPT_DIR"/echocolor.sh -y "The " -Y "$0 script" -y " installs a plugin release archive in a Godot project"
	echo
	"$SCRIPT_DIR"/echocolor.sh -Y "Syntax:"
	"$SCRIPT_DIR"/echocolor.sh -y "	$0 -t <target directory path> -z <zip file path> [-h]"
	echo
	"$SCRIPT_DIR"/echocolor.sh -Y "Options:"
	"$SCRIPT_DIR"/echocolor.sh -y "	h	display usage information"
	"$SCRIPT_DIR"/echocolor.sh -y "	t	specify the path of the Godot project (the directory that contains project.godot)"
	"$SCRIPT_DIR"/echocolor.sh -y "	z	specify the path of the release archive"
	echo
	"$SCRIPT_DIR"/echocolor.sh -Y "Examples:"
	"$SCRIPT_DIR"/echocolor.sh -y "	* install plugin in project"
	"$SCRIPT_DIR"/echocolor.sh -y "		$> $0 -t /mypath/myproject -z ../myzipfile.zip"
	echo
}


function display_status()
{
	echo
	"$SCRIPT_DIR"/echocolor.sh -c "********************************************************************************"
	"$SCRIPT_DIR"/echocolor.sh -c "* $1"
	"$SCRIPT_DIR"/echocolor.sh -c "********************************************************************************"
	echo
}


function display_warning()
{
	"$SCRIPT_DIR"/echocolor.sh -y "$1"
}


function display_error()
{
	"$SCRIPT_DIR"/echocolor.sh -r "$1"
}


while getopts ":ht:z:" option; do
	case $option in
		h)
			display_help
			exit;;
		t)
			if [[ -n $OPTARG ]]
			then
				target_directory=$OPTARG
			fi
			;;
		z)
			if [[ -n $OPTARG ]]
			then
				zip_file_path=$OPTARG
			fi
			;;
		:)
			display_error "Error: Option -$OPTARG requires a value"
			echo
			display_help
			exit 1;;
		\?)
			display_error "Error: Invalid option: -$OPTARG"
			echo
			display_help
			exit 1;;
	esac
done

shift $((OPTIND - 1))

# Eg. a wildcard for the zip file that matches more than one archive
if [[ $# -gt 0 ]]
then
	display_error "Error: Unexpected arguments: $*"
	exit 1
fi

if [[ -z "$target_directory" || -z "$zip_file_path" ]]
then
	display_error "Error: Both the target directory (-t) and the zip file (-z) must be specified"
	echo
	display_help
	exit 1
fi

if [[ ! -f "$zip_file_path" ]]
then
	display_error "Error: zip file '$zip_file_path' not found"
	exit 1
fi

temp_directory=$(mktemp -d)
trap 'rm -rf "$temp_directory"' EXIT

# Release archives keep their files under res/, which stands for the root directory of the project
if ! unzip -q "$zip_file_path" 'res/*' -d "$temp_directory"
then
	display_error "Error: '$zip_file_path' is not a plugin release archive"
	exit 1
fi

if [[ ! -d "$target_directory" ]]
then
	display_status "Creating target directory $target_directory"
	mkdir -p "$target_directory"
fi

display_status "Installing $zip_file_path in $target_directory"

cp -R "$temp_directory/res/." "$target_directory"

echo "Installed:"
(cd "$temp_directory/res" && find . -mindepth 2 -maxdepth 2 | sed 's|^\./|	|' | sort)
