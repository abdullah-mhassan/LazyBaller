<div align="center">

# LazyBaller

*Too lazy to type `/warp home` every time someone visits?*
*Yeah… same. That's why LazyBaller exists.*

[![Minecraft 26.2+](https://img.shields.io/badge/Minecraft-26.2%2B-3C8527?style=flat-square)](#installation--requirements)
[![Fabric Loader](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)](#installation--requirements)
[![Java 25+](https://img.shields.io/badge/Java-25%2B-ED8B00?style=flat-square)](#installation--requirements)
[![Build](https://img.shields.io/github/actions/workflow/status/abdullah-mhassan/LazyBaller/build.yml?branch=main&style=flat-square&label=Build)](https://github.com/abdullah-mhassan/LazyBaller/actions/workflows/build.yml)
[![License](https://img.shields.io/github/license/abdullah-mhassan/LazyBaller?style=flat-square&color=blue)](LICENSE)
[![Modrinth](https://img.shields.io/badge/Modrinth-LazyBaller-00AF5C?style=flat-square&logo=modrinth&logoColor=white)](https://modrinth.com/mod/lazyballer)
[![Discord](https://img.shields.io/discord/1484830725277614100?style=flat-square&color=5865F2&logo=discord&logoColor=white&label=Discord)](https://discord.gg/TwXGM8U52S)

</div>

**LazyBaller** is a lightweight, client-side Fabric mod for **Hypixel SkyBlock** on **Minecraft 26.2+** (including **26.3+**). When someone visits your island, it displays a clear HUD and chat prompt so you can warp home or dismiss the alert with a single explicit key press — keeping everything Hypixel-safe with no automatic warping.

> [!NOTE]
> **Early Development (`v0.1.1`):** LazyBaller is still in its early `0.x` stage for Minecraft `26.2+` with more features planned. Have an idea or found a bug? Share it on [Discord](https://discord.gg/TwXGM8U52S) or open an issue on [GitHub Issues](https://github.com/abdullah-mhassan/LazyBaller/issues)!

---

## Features

- **Hypixel-safe On Key Press workflow** — never sends commands automatically; `/warp home` is only triggered when you explicitly press your Accept key.
- **Spoof-resistant visitor detection** — strictly validates incoming Hypixel SkyBlock island visitor system messages and ignores player chat and action-bar overlays.
- **Clear HUD & chat prompts** — displays a synchronized 10-second title/subtitle banner and chat alert showing your current keybinds, clearing immediately once you act or when the timer expires.
- **Screen-safe native keybinds** — registered as standard Minecraft keybinds (`F6` to warp home, `F7` to ignore) that never fire while typing in chat or browsing menus and GUIs.
- **In-game update notifications** — checks Modrinth asynchronously and shows a clickable `[Download]` notice once per session when entering Hypixel SkyBlock (notify-only, with optional Beta notifications and `/lazyballer update`).
- **Easy in-game configuration** — toggle visitor alerts, update checks, beta notifications, and rebind keys anytime via `/lazyballer`, Minecraft Controls, or optionally Mod Menu.

## How It Works

1. A visitor arrives on your SkyBlock island and LazyBaller validates the system notification.
2. A 10-second prompt appears on your HUD and in chat with your active keybinds.
3. Press **Accept** (default `F6`) to run `/warp home`, press **Decline** (default `F7`) to ignore it, or do nothing and let the prompt clear automatically.

## Installation & Requirements

| Requirement | Version |
| :--- | :--- |
| **Minecraft** | `26.2+` *(verified on `26.2` & `26.3`)* |
| **Fabric Loader** | `>= 0.19.3` |
| **Fabric API** | Latest for your Minecraft version |
| **Java** | `25+` |
| **Mod Menu** *(optional)* | `>= 20.0.0` |

1. Install [Fabric Loader](https://fabricmc.net/) (`>= 0.19.3`) with **Java 25+**.
2. Download **LazyBaller** from [Modrinth](https://modrinth.com/mod/lazyballer) and place it alongside **Fabric API** in your `.minecraft/mods` folder.
3. Launch Minecraft — you're ready to go.

## Configuration

- **In-game screen:** Run `/lazyballer` to toggle visitor alerts, **Update Checker**, **Beta Updates**, and rebind keys.
- **Manual update check:** Run `/lazyballer update` anytime in chat to check Modrinth for the latest compatible version.
- **Minecraft Controls:** Rebind anytime under **Options → Controls → Key Binds** (`LazyBaller` category).
- **Mod Menu *(optional)*:** Open the same configuration screen directly from your Mods list when Mod Menu (`>= 20.0.0`) is installed.

## Community & Feedback

Got feature ideas, questions, or bug reports?

- Join the community on **[Discord](https://discord.gg/TwXGM8U52S)**
- Report bugs or request features on **[GitHub Issues](https://github.com/abdullah-mhassan/LazyBaller/issues)**
- Download releases on **[Modrinth](https://modrinth.com/mod/lazyballer)**

## License

LazyBaller is free and open-source software licensed under the [GNU General Public License v3.0](LICENSE).
