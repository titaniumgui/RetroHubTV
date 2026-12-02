# Changelog

All notable changes are listed here. Versions follow `MAJOR.MINOR.PATCH`.

## 1.4 and Windows 1.0.1 - 2026-12-02

### Added
- Support for over 100 more systems on Android TV and Windows, including PlayStation 2, GameCube, Wii, 3DS, Amiga,
  Commodore 64, MS-DOS and more arcade sets. Name a game folder after its system and discovery recognises it.
  PS2 memory cards are managed by the core, so profiles may share them.
- New systems are added automatically when RetroHub starts. Systems you remove stay removed, and the option can be
  turned off in Settings.
- **Play online** on each game page hosts or joins a game with RetroArch's netplay. On Android TV, you start or join
  the session from RetroArch's menu, with the settings already filled in.

## Windows 1.0.0 - 2026-12-01

### Added
- RetroHub TV for Windows 1.0.0: a new `desktop` module that shares the data, discovery, metadata and translation code
  with the Android app. See [docs/WINDOWS.md](docs/WINDOWS.md).

## 1.3 - 2026-11-28

### Added
- Arabic language support with a right-to-left layout, Arabic plural forms, and Arabic dates and times.
- A language screen on first launch, and a Language option in Settings.

### Fixed
- System list showed ".no extensions" when a system had no file extensions.

## 1.2.1 - 2026-11-20

### Added
- Return to RetroHub from a game with a controller shortcut (hold Start by default, configurable).
- Close Content in RetroArch now returns to RetroHub.
- A reminder on each game page explaining how to get back.

## 1.2 - 2026-11-20

### Fixed
- Black screen with RetroArch's Google Play edition. RetroHub now launches through RetroArch's folder grants using its
  `saf://` path format.

### Changed
- Profile configs, saves and states moved to `Android/media/<package>/RetroHub`, which every RetroArch build can access.
- Discovery reads RetroArch's playlists and history from its media folder.

### Added
- "Game access" status in Settings and clear instructions when RetroArch can't open a folder.

## 1.1.1 - 2026-11-20

### Changed
- Close any RetroArch process left in the background before launching a game.

## 1.1 - 2026-11-20

### Added
- Automatic core selection per system, with a compatible-core picker.
- Flexible folder recognition (`PS1Games`, `SegaGenesis`, and similar).
- Disc handling: `.bin` tracks and `.m3u` discs are listed as one game.

### Fixed
- The About section in Settings couldn't be reached with the D-pad.
- Page subtitles crowded the action buttons.

## 1.0.0 - 2026-11-20

### Added
- Top-shelf TV interface, game library, details, favourites, recently played and search.
- ROM scanning with path and Storage Access Framework folders.
- Launching through an existing RetroArch installation.
- Profiles with separate history, saves and states; Resume and Start fresh.
- Automatic metadata and artwork from libretro.
- Automatic RetroArch detection and Find my games.
- Lite mode and low-memory design.
