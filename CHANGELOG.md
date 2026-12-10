# Changelog

All notable changes to **LazyBaller** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- In-game update notifications via Modrinth when entering Hypixel SkyBlock, with a clickable `[Download]` link shown once per session.
- `/lazyballer update` command to manually check for updates at any time.
- **Update Checker** and **Beta Updates** toggles in `/lazyballer` settings (stable users only receive stable update notices unless they opt in to betas).

### Changed
- Automated GitHub Releases now mark alpha, beta, and release-candidate builds as pre-releases automatically.

## [0.1.0] - 2026-12-06

### Added
- Initial release for Minecraft `26.2+` and `26.3+` (Fabric Loader `>=0.19.3`, Java `25+`).
- Incoming SkyBlock island visitor detection with spoof-resistant chat parsing, HUD title prompt, and 10-second manual warp/ignore keybinds (`F6` / `F7`).
- In-game `/lazyballer` settings screen and optional Mod Menu integration.
