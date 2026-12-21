#!/bin/bash
#
# Copyright (c) 2024-present Godot Mobile Plugins (https://github.com/godot-mobile-plugins)
#
# Renders Godot Asset Store thumbnails from template.html and plugins.txt.
#
# Usage: ./render.sh [name ...]
#   With no names, renders every line of plugins.txt. Writes <name>.png, <name>.webp and a
#   contact sheet (sheet.png) to build/thumbnails/ at the repository root.
#
# Requires Google Chrome (headless) and cwebp (brew install webp).

set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT_DIR=$(realpath "$SCRIPT_DIR/../..")
OUT_DIR=$ROOT_DIR/build/thumbnails
CHROME=${CHROME:-"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"}

if [[ ! -x "$CHROME" ]]; then
	echo "Google Chrome not found at '$CHROME'. Set CHROME to its executable." >&2
	exit 1
fi
if ! command -v cwebp > /dev/null; then
	echo "cwebp not found. Install it with 'brew install webp'." >&2
	exit 1
fi

urlencode() {
	python3 -I -c 'import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))' "$1"
}

PROFILE_DIR=$(mktemp -d)
trap 'rm -rf "$PROFILE_DIR"' EXIT

screenshot() {
	local width=$1 height=$2 out=$3 url=$4
	"$CHROME" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="$PROFILE_DIR" \
		--window-size="$width,$height" --force-device-scale-factor=1 --screenshot="$out" "$url" > /dev/null 2>&1
}

mkdir -p "$OUT_DIR"
rendered=()

while IFS='|' read -r name icon line1 line2 tagline; do
	[[ -z "$name" || "$name" == \#* ]] && continue
	if [[ $# -gt 0 && ! " $* " == *" $name "* ]]; then
		continue
	fi

	url="file://$SCRIPT_DIR/template.html?icon=$icon&l1=$(urlencode "$line1")&l2=$(urlencode "$line2")"
	url+="&tag=$(urlencode "$tagline")"
	screenshot 1920 1080 "$OUT_DIR/$name.png" "$url"
	cwebp -quiet -q 90 "$OUT_DIR/$name.png" -o "$OUT_DIR/$name.webp"
	echo "Rendered $OUT_DIR/$name.webp"
	rendered+=("$name")
done < "$SCRIPT_DIR/plugins.txt"

if [[ ${#rendered[@]} -eq 0 ]]; then
	echo "No matching entries in plugins.txt" >&2
	exit 1
fi

# Contact sheet: three thumbnails per row at quarter size
{
	echo '<html><body style="margin:0;background:#444;display:flex;flex-wrap:wrap;width:1500px">'
	for name in "${rendered[@]}"; do
		echo "<img src='$name.png' style='width:480px;height:270px;margin:10px 10px 0 10px'>"
	done
	echo '</body></html>'
} > "$OUT_DIR/sheet.html"
rows=$(((${#rendered[@]} + 2) / 3))
screenshot 1500 $((rows * 280 + 10)) "$OUT_DIR/sheet.png" "file://$OUT_DIR/sheet.html"
echo "Contact sheet: $OUT_DIR/sheet.png"
