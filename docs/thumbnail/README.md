# Asset Store Thumbnails

The Godot Asset Store thumbnails of all Godot Mobile Plugins assets are rendered from one HTML template, so they share a
layout, font and background.

| File | Purpose |
|---|---|
| `template.html` | The 1920x1080 design: icon on the left, two-line title and tagline on the right. |
| `plugins.txt` | One line per thumbnail: output name, icon key (in `ICONS`), title lines and tagline. |
| `render.sh` | Renders thumbnails with headless Google Chrome and converts them to `.webp` with `cwebp`. |

## Rendering

```
./docs/thumbnail/render.sh                       # every thumbnail in plugins.txt
./docs/thumbnail/render.sh connection-state-plugin share-plugin
```

The `.png` and `.webp` files and a contact sheet (`sheet.png`) are written to `build/thumbnails/`.

Requirements: Google Chrome (set `CHROME` if it isn't in `/Applications`) and `cwebp` (`brew install webp`).

## Adding a plugin

1. Add its icon to `ICONS` in `template.html`: an `accent` color and SVG markup in a 100x100 view box.
2. Add a line to `plugins.txt`.
3. Run `render.sh` with the new name and check the result.

## Store requirements

- `.webp` recommended, 1920x1080 (16:9 is mandatory, at least 1280x720), at most 600 KB.
- A simple, recognizable icon; no feature lists or crowded designs. It must stay readable at small sizes.
- Requested by the Asset Store administrators: no platform badges (Android, iOS), and the tagline at 1.5x its
original size (84px).

## Uploading

On the asset's manage page, open **Media**, choose the `.webp` in **Store Thumbnail**, then click **Save**. Choosing
the file alone doesn't save it.
