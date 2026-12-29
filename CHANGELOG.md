# Changelog

Changes are grouped according to Keep a Changelog.

## [Unreleased]

## [2.2.0] - 2026-12-30

### Added

- Show the attack and use readiness icon for blocks as well as entities.
- Start vanilla block breaking on a locked attack press. Holding continues on the same block only, with instant breaking in creative mode.
- Manage the Temurin 25 toolchain and Windows build, test, graphics and standalone tasks with mise.

### Changed

- Replace the preview state button with timed hover on the table or player. The icon follows the pointer inside the selected model.
- Revalidate both action timers when a click finds a different target. Preserve independent use readiness on release over the same unbroken block.

## [2.1.1] - 2026-12-29

### Changed

- Share one preview distance and a four-state readiness button. Only use-ready states highlight the block.
- Show a mouse icon for entity readiness. Its active halves use the configured lock color.

### Removed

- Remove the indicator selector and the two single-action color settings. Saving removes their legacy keys while preserving other settings.

## [2.1.0] - 2026-12-29

### Added

- Simulate block and entity distances and readiness independently, including simultaneous locks in both preview layouts.

## [2.0.2] - 2026-12-29

### Fixed

- Draw the painting row from the active painting atlas to prevent a crash when scrolling or searching the entity allowlist with More Culling enabled.
- Preserve long search queries in both allowlists when MaLiLib limits other text fields to 12 characters.

## [2.0.1] - 2026-12-29

### Fixed

- Recover localized picker labels hidden by blank resource pack translations. Search includes recovered names.
- Both allowlists now support thumb dragging and track clicks.
- Scale the preview table and avatar separately, with matching outlines in both layouts.
- Register VeilReach in the MaLiLib config switcher. Move both allowlist buttons to the bottom to leave the dropdown clear.

## [2.0.0] - 2026-12-29

### Added

- Interactive preview of distance, visibility and action cues with the active crafting table model and player skin.
- Visible allowlist rows use live block icons or native entity renderers, with a fallback when no model data is available.
- A single MaLiLib settings page in Controls, Mod Menu and a configurable hotkey, with searchable checkbox dialogs.
- External MaLiLib 0.30.4 for Minecraft 26.3, native combination keys and vanilla key mapping mirrors.
- One-shot entity attacks within native weapon reach, shared or independent action timers, and four cue modes.
- Separate near and far transparency controls for models and outlines, with an opaque ready cue.
- Independent visibility distance and registry-based block and entity allowlists.
- Versioned JSON preferences with atomic backups and import from 1.1.0.

### Changed

- MaLiLib is now required and provided separately. Mod Menu remains optional.
- Display range is independent of native reach. A selected front target keeps priority.
- Preview rendering skips off-screen blocks. The model pass remains visible even with fully transparent outlines.

## [1.1.0] - 2026-12-28

### Added

- Distance-faded block and entity models, with use after a confirmed aim.
- An outlines-only setting and a persistent Z toggle.
