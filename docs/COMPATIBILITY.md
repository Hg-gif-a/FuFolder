# Compatibility and hook points

FuFolder hooks private classes in the ColorOS launcher. This document records the
entry points verified against ColorOS 16.4.5 (`com.android.launcher`); they are not a
stable public API and may change with launcher updates.

## Target environment

- OnePlus 12, ColorOS 16.4.5, Android 16
- Launcher package: `com.android.launcher`
- LSPosed legacy API 82

## Folder backgrounds

### Closed folder background path

ColorOS 16.4.5 stores the folder background in an
`OplusPreviewBackground.mBgView` which is a `FolderRoundImageView`. FuFolder hooks
`FolderRoundImageView.onDraw` before the original draw:

- If a custom style is configured, it draws the custom background and skips the
  original `onDraw`, so the system background (including its blur/cover drawables)
  is not layered underneath.
- If the style is “follow system”, the original draw continues normally.

Older / alternative paths are also hooked:

- `OplusPreviewBackground.drawBackground(Canvas)`
- `OplusPreviewBackground.drawBackground(Canvas, ConvertBgParams, ItemInfo)`
- `PreviewBackground.drawBackground(Canvas)`

### Folder classification

- `FolderIcon` / `FlexibleFolderIcon` / `BigFolderIcon` class checks.
- `FolderInfo.spanX`, `spanY`, `options`.
- Big-folder option bits:
  - `8`: 3×3 / nine-grid
  - `16`: 2×2 / four-grid
  - `32`: highlight first app
- `FolderInfo.getPreviewColumn()` / `getPreviewRow()` for 3×1 and 1×3.
  In ColorOS 16.4.5 the actual cell spans are 2×1 / 1×2.

## App cards

- `LauncherCardView.dispatchDraw(Canvas)` for the card underlay.
- `USCardContainerView.drawBackgroundIfNecessary(Canvas)` and its background data
  for the large rounded card container.

## Widgets

- `LauncherAppWidgetHostView.onAttachedToWindow()` for the experimental widget
  background replacement. Only the host view's underlay can be replaced; content
  drawn by the widget itself is not affected.

## Bottom dock

- `OplusHotseat.mShortcutsAndWidgets` is the dock icon container.
- `OplusHotseat.setDockerBackground()` installs the system dock background.
- FuFolder wraps that background in a custom `Drawable`, keeps the original
  drawable for “follow system”, and delegates system alpha animations to it.
- `OplusHotseat.createBlurDrawable()` and `onLayout()` are hooked to keep the custom
  drawable applied without repeatedly allocating blur drawables.

## Nine-patch support

- Source `.9.png` files are parsed from the 1px black marker border.
- Compiled `.9.png` files are parsed from the PNG `npTc` chunk:
  - 32-byte header; offsets are little-endian.
  - `xDivs` / `yDivs` arrays are big-endian.
  - The bitmap has no marker border, so drawing uses a zero content offset.
- Image scale is ignored in nine-patch mode.

## Debugging

LSPosed logs from this module use the legacy prefix `FolderStyle`. Useful messages
include hook installation status and the first exception from a failed draw path.
The in-app connection-status panel also reports install and runtime diagnostics.

If a launcher update changes a class or method, the defensive `findClassIfExists`
checks should let the module fail gracefully for that target instead of crashing
the launcher. Please open an issue with the launcher version and filtered log.
