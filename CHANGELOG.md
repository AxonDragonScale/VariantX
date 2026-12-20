<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# VariantX Changelog

## [Unreleased]
### Added
- Gradle online/offline mode toggle in the dialog's action row
- Repo-hosted `samples/single-app` and `samples/multi-app` projects covering single/multi app modules, single/multi flavor dimensions, no flavors, custom build types, and ignored library modules
- Gradle tasks `runSampleSingleApp` and `runSampleMultiApp` to launch Android Studio on each sample

### Changed
- Dialog now seeds from the variant Android Studio actually has selected, instead of a stale persisted selection
- Build / Install no longer triggers a redundant Gradle sync when the target variant is already selected
- Run now launches an Android run configuration (existing or temporary) instead of only running `install<Variant>`
- Dialog stays open and does not save state when applying a variant fails
- Favorites validate complete dimension coverage and stored variant names; stale favorites show a warning icon
- Enter activates Run, and Set / Build / Run / Pin have keyboard mnemonics
- Supported Android Studio range widened to 2025.1 through 2026.2, with plugin verifier checks against 2025.1.4.8 and 2026.2.3.6

### Fixed
- Wait for variant-change Gradle sync (or cached variant switch) before launching Gradle build/run tasks
- Handle cancelled/skipped syncs instead of leaving listeners hanging
- Backtrack when decomposing multi-dimension variant names with prefix-ambiguous flavors
- Guard against empty flavor dimensions in module detection and dialog state restoration
- Right-click Remove works anywhere on a favorite row
- README version compatibility now matches the plugin's `sinceBuild` (251+)

## [0.2.0]
### Added
- Fix duplicates in the variant selector dialog

## [0.1.0]
### Added
- "Build" action: assembles the selected variant without launching the app
- Dialog keyboard shortcuts: press `R` / `B` / `S` to trigger Run / Build / Sync directly
- Fix bug where UI wouldn't reflect immediately on pin a variant

## [0.0.1]
### Added
- Keyboard shortcut `Cmd+Shift+X` / `Ctrl+Shift+X` to open variant selector dialog
- Automatic detection of Android app modules
- Flavor dimension and product flavor matrix with segmented controls
- Build type selection with segmented control
- Live variant name preview
- "Set" action to apply variant to all modules
- "Run" action to apply variant and launch the app
- Pin/unpin favorite variant combinations for quick recall
- Per-project state persistence (last used selection + favorites)
