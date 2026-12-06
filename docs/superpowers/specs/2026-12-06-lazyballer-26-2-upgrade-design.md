# LazyBaller 2.0 — Minecraft 26.2+ Migration & Quality Upgrade Design

## Intent & Why

LazyBaller is a client-side Fabric mod for Hypixel SkyBlock players (especially lowballers) that notifies you when someone visits your private island and lets you warp home with a single key press.

Today the mod targets Minecraft `1.21.10` (obfuscated Yarn, Java 21) and carries several bugs and Hypixel-compliance risks: chat spoofing via loose substring matching, key polling that fires while typing in chat or inside GUIs, a potential `NullPointerException` on empty config files, an unguarded `Instant Warp` auto-command mode, minor config screen UX bugs, zero automated tests, and leftover template/build files.

This project migrates LazyBaller to **Minecraft 26.2 and above** (including `26.3+` from a single JAR), removes `Instant Warp` in favor of a Hypixel-safe `On Key Press` workflow, separates testable core logic with JUnit 5 coverage, adds optional Mod Menu integration, and cleans up the repository.

## Goals

1. **Minecraft `26.2+` single-JAR compatibility (including `26.3+`):**
   - Build on Minecraft `26.2` (unobfuscated Mojang official names, Java 25, Gradle `9.5.1`, Fabric Loom `1.17`, Fabric Loader `>=0.19.3`, Fabric API `0.161.1+26.2`).
   - Declare `"minecraft": ">=26.2"` in `fabric.mod.json` and avoid every API that broke between `26.2` (GLFW) and `26.3` (SDL3), verified by compiling against `26.3` (`0.169.0+26.3`) as well.
2. **Hypixel-safe `On Key Press` behavior:**
   - Remove `Instant Warp` mode completely so `/warp home` is only ever sent in response to an explicit player key press.
3. **Hardened visitor detection & prompt lifecycle:**
   - Ignore action-bar (`overlay == true`) game messages.
   - Replace `msg.contains("is visiting Your Island!")` with a strict formatting-stripped, anchored regex that matches Hypixel SkyBlock island visitor messages (with optional `[SkyBlock]` prefix and optional rank bracket like `[MVP+]`, `[ዞ]`, etc.) while rejecting player chat (any `:` colon or extra text).
   - Sync HUD title display duration with the 200-tick (10-second) prompt window (`10` fade-in, `170` stay, `20` fade-out = `200` ticks) and immediately clear the title (`clearTitles()`) when accepted, declined, expired, disabled, or disconnected.
   - Never trigger Accept/Decline while a screen (chat, inventory, AH, Bazaar, config screen) is open; drain stale clicks when no visitor prompt is active; guard against unbound keybinds (`isUnbound()`).
4. **Native `KeyMapping` keybinds + cross-version input safety:**
   - Register Accept (`F6` default) and Decline (`F7` default) as standard Minecraft `KeyMapping`s under a `LazyBaller` category so they appear in `Options → Controls → Key Binds`, persist by platform-independent key name in `options.txt`, work identically on `26.2` (GLFW) and `26.3+` (SDL3), and never reference `org.lwjgl.glfw.GLFW`, `InputConstants.Type.KEYSYM`/`KEYBOARD`, `InputConstants.isKeyDown`, or compile-time `InputConstants.KEY_*` ints.
   - Keep convenient in-screen rebinding inside `/lazyballer` (`LazyBallerConfigScreen`) wired directly to those `KeyMapping`s (fixing the `> PRESSED A KEY <` typo to `> PRESS A KEY <`, resetting the other button's label if the user switches mid-bind, preserving key-swap on collision, and using Escape to cancel).
5. **Resilient configuration & clean architecture with unit tests:**
   - Extract pure Java `VisitorMessageParser` and `VisitorPromptTracker` (zero Minecraft dependencies) plus `Path`-parameterized `LazyBallerConfig` load/save.
   - Handle missing, empty (`null` Gson result), malformed, and legacy v1.0.0 (`instantWarp`, `acceptKeyCode`, `declineKeyCode`) `lazyballer.json` files without crashing, logging warnings via SLF4J instead of `printStackTrace()`.
   - Add JUnit 5 unit tests covering visitor regex matching/spoofing rejection, prompt timer/accept/decline/expiry/reset transitions, and config serialization/edge cases, executed automatically by `./gradlew test` and `./gradlew build`.
6. **Optional Mod Menu integration:**
   - Implement `ModMenuApi` (`compileOnly` dependency on `com.terraformersmc:modmenu:20.0.4`) so players with Mod Menu get a native config button pointing to `LazyBallerConfigScreen`, while players without Mod Menu have zero extra runtime dependency.
7. **Repository, metadata, CI, and documentation hygiene:**
   - Remove committed `build_output.txt` and unused template boilerplate (`LazyBaller.java`, `LazyBallerDataGenerator.java`, empty `lazyballer.mixins.json`, unused `fabric-datagen` build block).
   - Update `fabric.mod.json` `sources` and `issues` to `https://github.com/abdullah-mhassan/LazyBaller` (and `/issues`), set `mod_version=2.0.0`, require Java `>=25`, Fabric Loader `>=0.19.3`, and `minecraft >=26.2`, add `en_us.json` translations for keybind category/names, and update `README.md`.
   - Keep GitHub Actions CI (`.github/workflows/build.yml`) on Java 25 running `./gradlew build` (including tests) plus a `26.3` compile verification check.

## Non-Goals & Anti-Goals

- **Non-goals:**
  - Supporting Minecraft `1.21.x` or `26.1.x` from this branch (git history preserves `1.0.0` for `1.21.10`).
  - Adding new gameplay features beyond visitor detection/prompting (e.g., sound alerts, custom warp commands, visitor history, or multi-language localization beyond `en_us.json`).
  - Pulling in heavy config UI libraries (Cloth Config / YACL); the native Minecraft `Screen` stays lightweight and dependency-free.
- **Anti-goals (what would make this a failure even if it builds):**
  - Any automated server command sent without explicit player input.
  - Any compile-time or runtime dependency on `GLFW`, `KEYSYM`, `KEYBOARD`, `InputConstants.isKeyDown`, or inlined `static final int` key constants that would crash or misbind on Minecraft `26.3+`.
  - Requiring Mod Menu at runtime (the mod must load cleanly with only Fabric Loader + Fabric API).
  - Breaking `/lazyballer` opening due to chat screen closing or allowing server-supplied clickable chat text to open the screen (use `FabricClientCommandSource::attended`).

## Constraints

- **Target runtime:** Minecraft `>=26.2` (built against `26.2`, verified to compile against `26.3`), Fabric Loader `>=0.19.3`, Fabric API `*`, Java `>=25`, client environment only (`"environment": "client"`).
- **Build toolchain:** Gradle `9.5.1`, `net.fabricmc.fabric-loom` (`1.17-SNAPSHOT` or latest `1.17.x`), no Yarn/mappings, `implementation` / `compileOnly` (no `modImplementation`). Local dev environment needs JDK 25 installed before running `./gradlew`.
- **26.2 → 26.3 binary-compatibility rules (hard constraint):**
  - Default key codes resolved at runtime via `InputConstants.getKey("key.keyboard.f6").getValue()` and `"key.keyboard.f7"`, passed to the 3-argument `new KeyMapping(name, keyCode, category)` constructor.
  - Key capture in `LazyBallerConfigScreen#keyPressed(KeyEvent)` uses `InputConstants.getKey(event)` and checks cancel via `InputConstants.getKey(event).equals(InputConstants.getKey("key.keyboard.escape"))`, ignoring `InputConstants.UNKNOWN`.
  - Screen/HUD calls use `Minecraft#gui` (`gui.setScreen(...)`, `gui.screen()`, `gui.hud.setTitle(...)`, `setSubtitle(...)`, `setTimes(...)`, `clearTitles()`).
  - Screen rendering overrides `extractRenderState(GuiGraphicsExtractor, int, int, float)` and uses full ARGB colors (`0xFFFFFFFF`).
  - Chat formatting uses `Component` + `Style`/`ChatFormatting` (no raw `§` formatting codes in outgoing messages).
  - Client command registration uses `ClientCommands.literal("lazyballer").requires(FabricClientCommandSource::attended)`.
- **License & package:** Keep GPL v3.0 license and existing package root `com.odba.lazyballer` and mod ID `lazyballer`.

## Approaches Considered

1. **Clean 26.2+ upgrade with separated pure logic, JUnit 5 tests, native `KeyMapping`, and optional Mod Menu (Chosen):**
   - Migrates to 26.2+ with `KeyMapping` for seamless `26.2`/`26.3+` compatibility, extracts testable pure-Java core (`VisitorMessageParser`, `VisitorPromptTracker`, `Path`-based `LazyBallerConfig`), adds JUnit 5 tests and optional Mod Menu integration, and cleans up repo boilerplate.
   - *Trade-off:* Adds 3 small classes and JUnit 5 / `compileOnly` Mod Menu dependencies, in exchange for automated test coverage, native Controls + Mod Menu UX, and verified `26.2`/`26.3+` single-JAR compatibility.
2. **Minimal in-place port (Rejected):**
   - Port the existing 3 Java files in place without extracting core logic, adding unit tests, or integrating Mod Menu.
   - *Trade-off:* Fewer files, but leaves chat-spoofing regex and config edge cases untested and omits Mod Menu config button support.
3. **Multi-version support for `1.21.10` + `26.2+` (Rejected):**
   - Maintain both obfuscated Yarn/Java 21 and unobfuscated Mojang/Java 25 targets (e.g., via Stonecutter).
   - *Trade-off:* High build and maintenance complexity for a small mod; `1.0.0` for `1.21.10` remains available in git history.

## Architecture & Decisions

### Package & File Structure
- `com.odba.lazyballer.LazyBallerClient` — Client entrypoint (`MOD_ID`, `LOGGER`), registers `KeyMapping`s (`acceptKey`, `declineKey`), `/lazyballer` command, `ClientReceiveMessageEvents.GAME`, and `ClientTickEvents.END_CLIENT_TICK`.
- `com.odba.lazyballer.core.VisitorMessageParser` — Pure Java helper: strips `§[0-9a-fk-orA-FK-OR]`, trims, rejects `:`, matches `^(?:\[SkyBlock\] )?(?:\[[^\]\n:]+\] )?([A-Za-z0-9_]{1,16}) is visiting Your Island!$`, returns `Optional<String>`.
- `com.odba.lazyballer.core.VisitorPromptTracker` — Pure Java state machine for pending visitor name and 200-tick countdown (`onVisitorDetected`, `tick`, `consumeAccept`, `consumeDecline`, `clear`, getters).
- `com.odba.lazyballer.config.LazyBallerConfig` — Holds `enabled` (default `true`); supports `load(Path)` / `save(Path)` for tests plus default `FabricLoader` config-dir singleton helpers (`lazyballer.json`).
- `com.odba.lazyballer.gui.LazyBallerConfigScreen` — Native `Screen` with `LazyBaller: ON/OFF`, `Accept Warp Key`, `Decline Warp Key`, and `Done` buttons; binds directly to the two `KeyMapping`s and persists via `KeyMapping.resetMapping()` + `minecraft.options.save()`.
- `com.odba.lazyballer.compat.ModMenuIntegration` — Implements `ModMenuApi`, returns `LazyBallerConfigScreen::new`.
- `src/main/resources/assets/lazyballer/lang/en_us.json` — English translations for the `LazyBaller` key category and two key mappings.
- `src/test/java/com/odba/lazyballer/...` — JUnit 5 unit tests for `VisitorMessageParser`, `VisitorPromptTracker`, and `LazyBallerConfig`.

### Key Behavioral Details
- **Config backward compatibility:** Old `lazyballer.json` files from v1.0.0 containing `instantWarp`, `acceptKeyCode`, or `declineKeyCode` are loaded cleanly by Gson (ignoring unknown fields and keeping `enabled`). Keybinds are owned solely by Minecraft's `KeyMapping` (`options.txt`), avoiding dual-source-of-truth desync and GLFW/SDL code incompatibility.
- **Tick & input lifecycle:**
  - When `!promptTracker.isPending()`, still drain `acceptKey.consumeClick()` and `declineKey.consumeClick()` every tick so key presses before a visitor arrives cannot retroactively fire.
  - When `promptTracker.isPending()`: if `client.player == null`, clear tracker and titles; if `client.gui.screen() == null`, check `!acceptKey.isUnbound() && acceptKey.consumeClick()` (warp via `client.player.connection.sendCommand("warp home")` if `connection != null`, clear tracker & titles, send chat feedback) else `!declineKey.isUnbound() && declineKey.consumeClick()` (clear tracker & titles, send ignore chat feedback); otherwise tick countdown and on expiry clear titles and send expiry chat feedback.
- **Visitor arrival while a prompt is already active:** Overwrites the pending visitor with the latest visitor name and resets the 200-tick countdown and HUD title.
- **Disabling the mod mid-prompt:** Turning `enabled` off in `LazyBallerConfigScreen` clears any active prompt and HUD titles on close so no stale prompt remains.

## Calls Made During Design (For Review)
- **Mod version (`2.0.0`):** No `+26.2` suffix since one universal JAR targets `>=26.2` (including `26.3+`).
- **Keybind single source of truth (`KeyMapping` / `options.txt`):** Removed raw GLFW key ints from `lazyballer.json` so keys stay valid across `26.2` (GLFW) and `26.3+` (SDL3) and stay in sync between `/lazyballer` and Minecraft's `Controls → Key Binds`.
- **Command security (`attended`):** `/lazyballer` uses `FabricClientCommandSource::attended` so server-crafted chat components cannot unexpectedly open the screen.
- **Preserved identity:** Kept package root `com.odba.lazyballer`, mod ID `lazyballer`, and GPL v3.0 license.

## What's Left to the Builder

- Exact Gradle/Loom/Fabric API/Mod Menu patch version verification against Maven during build setup (including exact `26.3` version overrides for the CI/local compatibility check).
- Exact chat message styling (`Style` colors) matching the visual feel of the existing `[LazyBaller]` messages using modern `Component` builders instead of `§` codes.
- Exact button layout coordinates and spacing in `LazyBallerConfigScreen` (3 main buttons + `Done`, since `Warp Mode` is removed).
- Exact JUnit test case matrix and CI workflow step structure for the `26.3` compile check.
- Installing JDK 25 in the dev environment so `./gradlew test` and `./gradlew build` run locally.
