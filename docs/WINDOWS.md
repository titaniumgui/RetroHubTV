# RetroHub TV for Windows

A fullscreen, controller-friendly front-end for the RetroArch already installed on your PC. It contains no emulator,
cores, games or BIOS files.

**Version 1.0.1** · Windows 10 or 11 (64-bit) · English and Arabic

## Install

1. Install [RetroArch](https://www.retroarch.com/) and the cores you want (**Online Updater → Core Downloader**).
2. Download `RetroHub-Windows-1.0.1.msi` from the
   [Windows 1.0.1 release](https://github.com/titaniumgui/RetroHubTV/releases/tag/windows-v1.0.1) and run it, or build
   it as shown below. The installer is not code-signed, so Windows
   SmartScreen may warn about it.
3. Choose your language, then press **Find my games automatically**.

## Controls

| Action | Controller (XInput) | Keyboard |
|---|---|---|
| Move | D-pad or left stick | Arrow keys |
| Select | A | Enter |
| Back | B | Esc or Backspace |
| Delete a character | X | Backspace |
| Settings / confirm typing | Start | |
| Fullscreen on/off | | F11 |
| Return from a game | Hold Start (configurable) | Esc |

The mouse works too. Controllers that only support DirectInput are not read; use them through an XInput wrapper such
as Steam Input.

## Finding games

RetroHub reads RetroArch's playlists and searches:

- `ROMs`, `Documents\ROMs`, `Games\ROMs` and `Emulation\roms`, plus `ROMs` folders on each drive
- folders named after a console (such as `NES` or `PS1Games`) in Downloads, Documents, Desktop, and RetroArch's
  folder
- RetroArch's `downloads` and `roms` folders
- any folder you add with **Add folder to search**

Each system uses one folder. If one console's games are in two places, the larger set is added; add a second system
under **Settings → Manage systems** for the other.

## Playing online

**Play online** on a game page uses RetroArch's netplay.

| Choice | What it does |
|---|---|
| Host: anyone can join | Lists the session in RetroArch's public lobby, with your profile name, through its relay server |
| Host: only people with my address | Home network or VPN. Over the open internet, forward port 55435 to your PC |
| Join with an address | Connects to the host's IP address or name (add `:port` if it isn't 55435) |
| Join from the public list | Starts the game; press F1, then Main Menu → Netplay → Refresh Netplay Host List |

Both players need the same game file and core. 8-bit and 16-bit systems work best; many 3D systems don't support
netplay. Online games start from the beginning and don't replace your auto-save. A netplay password set in RetroArch
applies when you host.

## Saves and your RetroArch settings

RetroHub starts RetroArch with your own `retroarch.cfg` plus a small per-launch file that sets the save folders,
auto-save and the quit shortcut. That file turns `config_save_on_exit` off, so nothing RetroHub adds is written into
your config. Settings you change inside RetroArch during a game started by RetroHub are therefore not saved
automatically; start RetroArch on its own to change them permanently.

With **Separate saves per profile + Resume** on, saves and states live in `%APPDATA%\RetroHubTV\profiles`, so
progress already in RetroArch's `saves` folder does not appear. Turn the option off to keep using RetroArch's folders.

Everything RetroHub stores is in `%APPDATA%\RetroHubTV`. Set the `RETROHUB_HOME` environment variable to use another
folder. If a game closes at once, check `retroarch.log` there.

## Build from source

Requires a JDK 17 or 21 that includes `jpackage`.

```
gradlew :desktop:run          # run from source
gradlew :desktop:test         # tests
gradlew :desktop:packageMsi   # desktop/build/compose/binaries/main/msi/
```

## How it relates to the Android app

The `desktop` module compiles the platform-neutral files (data model, queries, discovery rules, metadata matching,
launch settings, translations) directly from `app/src/main/java`; the list is in `desktop/build.gradle.kts`. Changes
there affect both apps. Screens, storage, scanning, launching and controller input are Windows-specific, so interface
changes must be made in both.

## Tested

On one Windows 11 PC with RetroArch and the PCSX ReARMed core: discovery of about 2,500 games, game info and artwork
for PlayStation, launching, auto-save, returning with Esc, Arabic, keyboard navigation, a physical controller, and the MSI
installer. **Not yet tested:** other cores and Windows 10.
