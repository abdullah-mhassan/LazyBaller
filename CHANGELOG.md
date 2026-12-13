# Changelog

All notable changes to **LazyBaller** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed
- **Categorized `/lazyballer` Settings Screen** — organized settings into clean **General**, **Visitors**, and **Updates** tabs.
- **Beta Updates Enabled by Default** — new installations now receive beta update notifications by default (can still be toggled off anytime in `/lazyballer` → **Updates**).

## [0.1.1] - 2026-12-09

### Added
- **In-Game Update Checker** — automatically checks Modrinth in the background and shows a clickable `[Download]` notice once per session when you enter Hypixel SkyBlock (notify-only; never downloads files automatically).
- **`/lazyballer update` Command** — manually check for new releases anytime from chat.
- **Update Settings in `/lazyballer`** — toggle **Update Checker** and optional **Beta Updates** independently (stable users only get notified of stable releases unless they opt in to betas).

## [0.1.0] - 2026-12-06

### Added
- Initial release for Minecraft `26.2+` and `26.3+` (Fabric Loader `>=0.19.3`, Java `25+`).
- Incoming SkyBlock island visitor detection with spoof-resistant chat parsing, HUD title prompt, and 10-second manual warp/ignore keybinds (`F6` / `F7`).
- In-game `/lazyballer` settings screen and optional Mod Menu integration.
