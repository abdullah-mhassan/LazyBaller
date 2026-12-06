# LazyBaller 2.0 (MC 26.2+) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Migrate LazyBaller from Minecraft `1.21.10` to a single-JAR `26.2+` (including `26.3+`) Fabric mod using a Hypixel-safe `On Key Press` workflow, separated testable core logic with JUnit 5 coverage, native `KeyMapping` keybinds, optional Mod Menu integration, and clean repo/CI hygiene.

**Architecture:** Pure Java core modules (`VisitorMessageParser`, `VisitorPromptTracker`, and `Path`-based `LazyBallerConfig`) hold all parsing, countdown state, and JSON persistence logic with zero Minecraft runtime coupling so JUnit 5 verifies them directly. Thin client adapters (`LazyBallerClient`, `LazyBallerConfigScreen`, `ModMenuIntegration`) bridge Fabric 26.2+ APIs and vanilla `KeyMapping`/`Gui`/`Hud`/`GuiGraphicsExtractor` without any GLFW/SDL-specific symbols so one JAR runs across both `26.2` (GLFW) and `26.3+` (SDL3).

**Tech Stack:** Java 25, Gradle `9.6.0`, Fabric Loom `1.17.21` (`net.fabricmc.fabric-loom`), Minecraft `26.2` (unobfuscated Mojang names; cross-compile verified on `26.3`), Fabric Loader `>=0.19.3`, Fabric API `0.161.1+26.2` (`0.169.0+26.3` for check), Mod Menu `20.0.4` (`compileOnly`; `21.0.2` for check), Gson, SLF4J, JUnit 5 (`5.14.5`).

**Spec:** `docs/superpowers/specs/2026-12-06-lazyballer-26-2-upgrade-design.md`

## Global Constraints

- Target runtime: Minecraft `>=26.2`, Fabric Loader `>=0.19.3`, Fabric API `*`, Java `>=25`, `"environment": "client"`.
- Build toolchain: Gradle `9.6.0`, `net.fabricmc.fabric-loom` `1.17.21`, no Yarn/mappings, `implementation` / `compileOnly` (no `modImplementation`).
- Mod identity & metadata: `mod_version=2.0.0`, mod ID `lazyballer`, package root `com.odba.lazyballer`, GPL v3.0 license, `sources` = `https://github.com/abdullah-mhassan/LazyBaller`, `issues` = `https://github.com/abdullah-mhassan/LazyBaller/issues`.
- `Instant Warp` is removed completely; `/warp home` is only ever sent upon explicit player key press.
- `26.2` → `26.3+` binary compatibility (hard constraint):
  - Never import or reference `org.lwjgl.glfw.*`, `InputConstants.Type.KEYSYM`, `InputConstants.Type.KEYBOARD`, `InputConstants.isKeyDown`, or compile-time `InputConstants.KEY_*` ints.
  - Resolve default keys at runtime via `InputConstants.getKey("key.keyboard.f6").getValue()` / `"key.keyboard.f7"` and register via 3-arg `new KeyMapping(name, keyCode, category)`.
  - Capture keys in `LazyBallerConfigScreen#keyPressed(KeyEvent)` via `InputConstants.getKey(event)`, cancel on `InputConstants.getKey("key.keyboard.escape")`, ignore `InputConstants.UNKNOWN`.
  - Use `Minecraft#gui` (`gui.setScreen`, `gui.screen`, `gui.hud.setTitle`, `setSubtitle`, `setTimes`, `clearTitles`), `Screen#extractRenderState(GuiGraphicsExtractor, int, int, float)` with ARGB `0xFFFFFFFF`, `Component` + `Style`/`ChatFormatting` (no raw `§` codes in outgoing text), and `ClientCommands.literal("lazyballer").requires(FabricClientCommandSource::attended)`.
- Mod Menu must remain strictly optional (`compileOnly`, `"suggests": { "modmenu": ">=20.0.0" }`).

## Review Focus

1. **Colored/formatted visitor messages vs spoofed player chat (`:` colon):** Hypixel sends `§`-colored rank tags like `§6[SkyBlock] §b[MVP§c+§b] §bNotch §eis visiting Your Island!` while trolls send player chat containing `:` — parser must strip formatting and match genuine messages while rejecting every chat spoof (pinned in Task 2).
2. **Special rank symbols, username length bounds, and null/blank input:** Hypixel ranks include Unicode symbols like `[ዞ]` and Minecraft usernames are `1–16` `[A-Za-z0-9_]` chars — parser must accept `[ዞ] TimeDeo` and 1/16-char names while rejecting null, blank, 17-char names, and trailing text (pinned in Task 2).
3. **Second visitor arriving mid-prompt & exact 200-tick boundary:** A second visitor arriving while a prompt is active must replace the visitor name and reset the timer to 200 ticks; tick 199 must remain pending, tick 200 must expire and return the expired name, and post-expiry accept/decline must return empty (pinned in Task 3).
4. **Empty, `"null"`, corrupted, and legacy v1.0.0 `lazyballer.json` files:** Gson returns `null` on empty/`null` files and throws `JsonSyntaxException` on malformed files — loader must never return `null` or throw, must default to `enabled = true` on broken files, and must preserve `enabled` from v1.0.0 configs containing `instantWarp`/`acceptKeyCode`/`declineKeyCode` (pinned in Task 4).
5. **Accidental `26.2`-only bytecode leakage breaking `26.3+`:** Compiling against `26.2` can silently inline constants or accept `GLFW`/`KEYSYM`/`isKeyDown` calls that crash on `26.3` — verified via `26.3` compile check and `javap` bytecode scan (pinned in Task 6).

---

### Task 1: Migrate Build Toolchain, Clean Boilerplate, & Establish Compilable MC 26.2+ Baseline

**Files:**
- Modify: `gradle/wrapper/gradle-wrapper.properties`
- Modify: `gradle.properties`
- Modify: `build.gradle`
- Modify: `src/main/resources/fabric.mod.json`
- Create: `src/main/resources/assets/lazyballer/lang/en_us.json`
- Delete: `build_output.txt`
- Delete: `src/main/java/com/odba/lazyballer/LazyBaller.java`
- Delete: `src/main/java/com/odba/lazyballer/LazyBallerDataGenerator.java`
- Delete: `src/main/resources/lazyballer.mixins.json`
- Modify: `src/main/java/com/odba/lazyballer/config/LazyBallerConfig.java`
- Modify: `src/main/java/com/odba/lazyballer/gui/LazyBallerConfigScreen.java`
- Modify: `src/main/java/com/odba/lazyballer/LazyBallerClient.java`

**Interfaces:**
- Produces (for Tasks 2–6):
  - Working Java 25 + Gradle `9.6.0` + `net.fabricmc.fabric-loom` `1.17.21` + JUnit 5 `5.14.5` build environment.
  - `LazyBallerClient`: `public static final String MOD_ID = "lazyballer"`, `public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID)`, `public static KeyMapping getAcceptKey()`, `public static KeyMapping getDeclineKey()`, `public static void clearActivePrompt(Minecraft client)`.
  - `LazyBallerConfigScreen(Screen parent)` compiling on 26.2+ (`Screen#extractRenderState`, `KeyEvent`, `Button.builder`).
  - `en_us.json` keys: `key.category.lazyballer.main`, `key.lazyballer.accept`, `key.lazyballer.decline`.

- [ ] **Step 1: Ensure JDK 25 is installed in the local environment**

Check `java -version`; if not JDK 25, install `openjdk-25-jdk` via `sudo apt-get update && sudo apt-get install -y openjdk-25-jdk` and point `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` (or `update-java-alternatives`).
Verify: `java -version` prints OpenJDK `25.x`.

- [ ] **Step 2: Remove leftover build output and unused template boilerplate**

Delete:
- `build_output.txt`
- `src/main/java/com/odba/lazyballer/LazyBaller.java`
- `src/main/java/com/odba/lazyballer/LazyBallerDataGenerator.java`
- `src/main/resources/lazyballer.mixins.json`

- [ ] **Step 3: Update Gradle wrapper, `gradle.properties`, and `build.gradle` for MC 26.2+ & JUnit 5**

Update `gradle/wrapper/gradle-wrapper.properties`:
- `distributionUrl=https\://services.gradle.org/distributions/gradle-9.6.0-bin.zip`

Update `gradle.properties`:
- `minecraft_version=26.2`
- `loader_version=0.19.3`
- `loom_version=1.17.21`
- `mod_version=2.0.0`
- `maven_group=com.odba.lazyballer`
- `archives_base_name=lazyballer`
- `fabric_api_version=0.161.1+26.2`
- `modmenu_version=20.0.4`
- `junit_version=5.14.5`
- Remove `yarn_mappings`.

Update `build.gradle`:
- Plugin: `id 'net.fabricmc.fabric-loom' version "${loom_version}"`
- Remove `fabricApi { configureDataGeneration { ... } }` block.
- Add repository: `maven { name = "Terraformers"; url = "https://maven.terraformersmc.com/releases/" }`
- Dependencies:
  - `minecraft "com.mojang:minecraft:${project.minecraft_version}"` (no `mappings`)
  - `implementation "net.fabricmc:fabric-loader:${project.loader_version}"`
  - `implementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_api_version}"`
  - `compileOnly "com.terraformersmc:modmenu:${project.modmenu_version}"`
  - `testImplementation platform("org.junit:junit-bom:${project.junit_version}")`
  - `testImplementation "org.junit.jupiter:junit-jupiter"`
  - `testRuntimeOnly "org.junit.platform:junit-platform-launcher"`
- Add `tasks.named('test', Test) { useJUnitPlatform() }`.
- Set Java release/sourceCompatibility/targetCompatibility to `25` (`JavaVersion.VERSION_25`).

- [ ] **Step 4: Update `src/main/resources/fabric.mod.json` and create `en_us.json`**

Update `src/main/resources/fabric.mod.json`:
- `description`: remove instant auto-warping claim; describe `On Key Press` visitor detection, `/lazyballer` settings menu, native Controls & Mod Menu support.
- `contact.sources`: `"https://github.com/abdullah-mhassan/LazyBaller"`
- `contact.issues`: `"https://github.com/abdullah-mhassan/LazyBaller/issues"`
- `entrypoints`: keep only `"client": ["com.odba.lazyballer.LazyBallerClient"]` (Task 5 will add `"modmenu"` once `ModMenuIntegration` exists).
- Remove `"mixins"` block.
- `depends`: `"fabricloader": ">=0.19.3"`, `"minecraft": ">=26.2"`, `"java": ">=25"`, `"fabric-api": "*"`.
- Add `suggests`: `"modmenu": ">=20.0.0"`.

Create `src/main/resources/assets/lazyballer/lang/en_us.json`:
```json
{
  "key.category.lazyballer.main": "LazyBaller",
  "key.lazyballer.accept": "Accept Visitor Warp",
  "key.lazyballer.decline": "Ignore Visitor"
}
```

- [ ] **Step 5: Port existing `LazyBallerConfig`, `LazyBallerConfigScreen`, and `LazyBallerClient` to compile on MC 26.2+**

Port all three files from Yarn 1.21.10 to Mojang 26.2+ official APIs while preserving clean baseline behavior (removing `Instant Warp` and all `GLFW` imports):
- `LazyBallerConfig`: keep `public boolean enabled = true;` (remove `instantWarp`, `acceptKeyCode`, `declineKeyCode`).
- `LazyBallerClient`:
  - Define `MOD_ID = "lazyballer"`, `LOGGER = LoggerFactory.getLogger(MOD_ID)`, `KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"))`.
  - Register `acceptKey` (`"key.lazyballer.accept"`, `InputConstants.getKey("key.keyboard.f6").getValue()`) and `declineKey` (`"key.lazyballer.decline"`, `InputConstants.getKey("key.keyboard.f7").getValue()`) via `KeyMappingHelper.registerKeyMapping` using the 3-arg `KeyMapping` constructor, with static getters `getAcceptKey()` / `getDeclineKey()` and `clearActivePrompt(Minecraft)`.
  - Register `/lazyballer` via `ClientCommandRegistrationCallback` + `ClientCommands.literal("lazyballer").requires(FabricClientCommandSource::attended)`.
  - Use `Minecraft#gui` (`gui.setScreen`, `gui.screen()`, `gui.hud.setTitle`, `setSubtitle`, `setTimes`, `clearTitles`), `LocalPlayer#sendSystemMessage`, `LocalPlayer#connection.sendCommand("warp home")`, and `Component` + `Style`/`ChatFormatting` (no raw `§` codes).
- `LazyBallerConfigScreen`:
  - Extend `net.minecraft.client.gui.screens.Screen`, override `init()`, `keyPressed(KeyEvent)`, `extractRenderState(GuiGraphicsExtractor, int, int, float)` (drawing centered title with `0xFFFFFFFF`), and `onClose()` (using `this.minecraft.gui.setScreen(this.parent)`).
  - Remove the `Warp Mode` button; keep `LazyBaller: ON/OFF`, `Accept Warp Key`, `Decline Warp Key`, and `Done`.

Verify actual 26.2 method signatures if Loom reports any compile mismatch (e.g., `GuiGraphicsExtractor#centeredText` / `Hud#setTitle` / `Hud#setTimes` / `Hud#clearTitles` / `KeyMappingHelper`).

- [ ] **Step 6: Verify the MC 26.2 build succeeds**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build`
Expected: `BUILD SUCCESSFUL` with `build/libs/lazyballer-2.0.0.jar` produced.

- [ ] **Step 7: Commit**

```bash
git add -A
git commit -m "build: migrate LazyBaller to Minecraft 26.2+ (Java 25, Loom 1.17)"
```

---

### Task 2: Extract & Test `VisitorMessageParser` (Chat Spoofing Prevention)

**Files:**
- Create: `src/test/java/com/odba/lazyballer/core/VisitorMessageParserTest.java`
- Create: `src/main/java/com/odba/lazyballer/core/VisitorMessageParser.java`
- Modify: `src/main/java/com/odba/lazyballer/LazyBallerClient.java`

**Interfaces:**
- Produces:
  - `com.odba.lazyballer.core.VisitorMessageParser`:
    - `public static String stripFormatting(String input)`
    - `public static Optional<String> parseVisitor(String rawMessage)`
- Consumes: none (pure Java).

- [ ] **Step 1: Write failing unit tests in `VisitorMessageParserTest.java`**

Cover all genuine Hypixel formats, formatting-code stripping, username bounds, and chat spoofing attacks (Review Focus items 1 & 2):

```java
package com.odba.lazyballer.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VisitorMessageParserTest {

    @ParameterizedTest
    @CsvSource({
            "'[SkyBlock] [MVP+] The_Blue_Nik is visiting Your Island!', The_Blue_Nik",
            "'[SkyBlock] NonPlayer is visiting Your Island!', NonPlayer",
            "'[MVP++] Notch is visiting Your Island!', Notch",
            "'[ዞ] TimeDeo is visiting Your Island!', TimeDeo",
            "'Steve is visiting Your Island!', Steve",
            "'§6[SkyBlock] §b[MVP§c+§b] §bNotch §eis visiting Your Island!', Notch",
            "'  [SkyBlock] A is visiting Your Island!  ', A",
            "'[SkyBlock] Player_123456789 is visiting Your Island!', Player_123456789"
    })
    void parsesValidHypixelVisitorMessages(String rawMessage, String expectedVisitor) {
        assertEquals(Optional.of(expectedVisitor), VisitorMessageParser.parseVisitor(rawMessage));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "[MVP+] Troll: [SkyBlock] Notch is visiting Your Island!",
            "§a[MVP+] Troll: §e[SkyBlock] Steve is visiting Your Island!",
            "Party > [VIP] Troll: Steve is visiting Your Island!",
            "Guild > Troll: Steve is visiting Your Island!",
            "From [MVP+] Troll: Steve is visiting Your Island!",
            "[LazyBaller] Steve is visiting your island!",
            "[SkyBlock] Steve is visiting Your Island! extra",
            "Prefix [SkyBlock] Steve is visiting Your Island!",
            "[SkyBlock] TooLongUsername17 is visiting Your Island!",
            "[SkyBlock] Bad-Name is visiting Your Island!",
            "is visiting Your Island!"
    })
    void rejectsSpoofedAndInvalidMessages(String rawMessage) {
        assertEquals(Optional.empty(), VisitorMessageParser.parseVisitor(rawMessage));
    }

    @Test
    void stripFormattingRemovesSectionCodes() {
        assertEquals("[SkyBlock] Steve", VisitorMessageParser.stripFormatting("§6[SkyBlock] §e§lSteve§r"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test --tests com.odba.lazyballer.core.VisitorMessageParserTest`
Expected: FAIL (`compileTestJava` fails: `cannot find symbol: class VisitorMessageParser`).

- [ ] **Step 3: Implement `VisitorMessageParser`**

In `src/main/java/com/odba/lazyballer/core/VisitorMessageParser.java`:
- Final utility class with private constructor.
- `stripFormatting(String input)`: returns `""` on `null`, otherwise replaces `§[0-9a-fk-orA-FK-OR]` with `""`.
- `parseVisitor(String rawMessage)`: returns `Optional.empty()` if `rawMessage == null`; strips formatting and trims; rejects if string contains `:`; matches compiled pattern:
  `^(?:\[SkyBlock\] )?(?:\[[^\]\n:]+\] )?([A-Za-z0-9_]{1,16}) is visiting Your Island!$`
  and returns `Optional.of(matcher.group(1))` when matched.

- [ ] **Step 4: Wire `VisitorMessageParser.parseVisitor` into `LazyBallerClient`**

In `LazyBallerClient`: replace inline substring/extract logic in `ClientReceiveMessageEvents.GAME` with `if (overlay) return;` and `VisitorMessageParser.parseVisitor(message.getString())`; remove the old `extractVisitorName` helper.

- [ ] **Step 5: Run tests to verify they pass**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test`
Expected: `BUILD SUCCESSFUL` with all `VisitorMessageParserTest` cases passing.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/odba/lazyballer/core/VisitorMessageParser.java src/test/java/com/odba/lazyballer/core/VisitorMessageParserTest.java src/main/java/com/odba/lazyballer/LazyBallerClient.java
git commit -m "feat: add strict VisitorMessageParser to prevent chat spoofing"
```

---

### Task 3: Extract & Test `VisitorPromptTracker` & Harden Client Tick/HUD Lifecycle

**Files:**
- Create: `src/test/java/com/odba/lazyballer/core/VisitorPromptTrackerTest.java`
- Create: `src/main/java/com/odba/lazyballer/core/VisitorPromptTracker.java`
- Modify: `src/main/java/com/odba/lazyballer/LazyBallerClient.java`

**Interfaces:**
- Produces:
  - `com.odba.lazyballer.core.VisitorPromptTracker`:
    - `public static final int PROMPT_DURATION_TICKS = 200`
    - `public void onVisitorDetected(String visitorName)`
    - `public Optional<String> tick()`
    - `public Optional<String> consumeAccept()`
    - `public Optional<String> consumeDecline()`
    - `public void clear()`
    - `public boolean isPending()`
    - `public String getVisitorName()`
    - `public int getTicksRemaining()`
- Consumes: `VisitorMessageParser.parseVisitor` (Task 2).

- [ ] **Step 1: Write failing unit tests in `VisitorPromptTrackerTest.java`**

Cover prompt activation, accept, decline, exact 200-tick expiry boundary, overwrite on second visitor mid-prompt, and post-clear no-op (Review Focus item 3):

```java
package com.odba.lazyballer.core;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class VisitorPromptTrackerTest {

    @Test
    void startsIdleAndReturnsEmptyOnActions() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.tick());
        assertEquals(Optional.empty(), tracker.consumeAccept());
        assertEquals(Optional.empty(), tracker.consumeDecline());
    }

    @Test
    void acceptReturnsVisitorAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Notch");
        assertTrue(tracker.isPending());
        assertEquals(VisitorPromptTracker.PROMPT_DURATION_TICKS, tracker.getTicksRemaining());
        assertEquals(Optional.of("Notch"), tracker.consumeAccept());
        assertFalse(tracker.isPending());
        assertEquals(Optional.empty(), tracker.consumeAccept());
    }

    @Test
    void declineReturnsVisitorAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Steve");
        assertEquals(Optional.of("Steve"), tracker.consumeDecline());
        assertFalse(tracker.isPending());
        assertEquals(Optional.empty(), tracker.consumeDecline());
    }

    @Test
    void expiresOnExact200thTickAndClearsState() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Alex");
        for (int i = 1; i < VisitorPromptTracker.PROMPT_DURATION_TICKS; i++) {
            assertEquals(Optional.empty(), tracker.tick(), "Should not expire on tick " + i);
            assertTrue(tracker.isPending());
        }
        assertEquals(Optional.of("Alex"), tracker.tick());
        assertFalse(tracker.isPending());
        assertEquals(0, tracker.getTicksRemaining());
        assertEquals(Optional.empty(), tracker.consumeAccept());
    }

    @Test
    void secondVisitorOverwritesPendingAndResetsCountdown() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("FirstVisitor");
        for (int i = 0; i < 195; i++) {
            tracker.tick();
        }
        assertEquals(5, tracker.getTicksRemaining());

        tracker.onVisitorDetected("SecondVisitor");
        assertTrue(tracker.isPending());
        assertEquals("SecondVisitor", tracker.getVisitorName());
        assertEquals(VisitorPromptTracker.PROMPT_DURATION_TICKS, tracker.getTicksRemaining());

        for (int i = 0; i < 10; i++) {
            assertEquals(Optional.empty(), tracker.tick());
        }
        assertEquals(Optional.of("SecondVisitor"), tracker.consumeAccept());
    }

    @Test
    void clearResetsPendingPrompt() {
        VisitorPromptTracker tracker = new VisitorPromptTracker();
        tracker.onVisitorDetected("Notch");
        tracker.clear();
        assertFalse(tracker.isPending());
        assertEquals("", tracker.getVisitorName());
        assertEquals(0, tracker.getTicksRemaining());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test --tests com.odba.lazyballer.core.VisitorPromptTrackerTest`
Expected: FAIL (`cannot find symbol: class VisitorPromptTracker`).

- [ ] **Step 3: Implement `VisitorPromptTracker`**

In `src/main/java/com/odba/lazyballer/core/VisitorPromptTracker.java`:
- Implement the state machine with `PROMPT_DURATION_TICKS = 200` (`pending`, `visitorName`, `ticksRemaining`) matching the interface and tests above. Ignore `null`/blank visitor names gracefully (fallback or no-op — prefer `Objects.requireNonNull` or guard).

- [ ] **Step 4: Wire `VisitorPromptTracker` and full HUD/input lifecycle into `LazyBallerClient`**

In `LazyBallerClient`:
- Replace raw static fields (`pendingVisitor`, `pendingVisitorName`, `promptTicksRemaining`) with `private static final VisitorPromptTracker PROMPT_TRACKER = new VisitorPromptTracker();`.
- When a visitor is detected (and `config.enabled && !overlay && client.player != null`):
  - Call `PROMPT_TRACKER.onVisitorDetected(visitorName)`.
  - Send styled chat prompt using live key display names (`acceptKey.getTranslatedKeyMessage()`, `declineKey.getTranslatedKeyMessage()`).
  - Set HUD title & subtitle on `client.gui.hud` with synced ticks: `setTimes(10, 170, 20)` (`10 + 170 + 20 = 200`).
- In `ClientTickEvents.END_CLIENT_TICK`:
  - Handle `shouldOpenConfig` → `client.gui.setScreen(new LazyBallerConfigScreen(null))`.
  - If `!PROMPT_TRACKER.isPending()`: drain stale clicks (`while (acceptKey.consumeClick()) {}` and `while (declineKey.consumeClick()) {}`) and return.
  - If `client.player == null`: call `clearActivePrompt(client)` and return.
  - If `client.gui.screen() == null`:
    - If `!acceptKey.isUnbound() && acceptKey.consumeClick()`: drain any remaining clicks, call `PROMPT_TRACKER.consumeAccept()`, clear HUD titles (`client.gui.hud.clearTitles()`), send chat confirmation, and if `client.player.connection != null` send `client.player.connection.sendCommand("warp home")`; return.
    - If `!declineKey.isUnbound() && declineKey.consumeClick()`: drain any remaining clicks, call `PROMPT_TRACKER.consumeDecline()`, clear HUD titles, send chat ignore notice; return.
  - Tick `PROMPT_TRACKER.tick()`: if expired, call `client.gui.hud.clearTitles()` and send expiry chat message.
- Implement `public static void clearActivePrompt(Minecraft client)` to clear `PROMPT_TRACKER` and (when `client != null && client.gui != null`) call `client.gui.hud.clearTitles()`.

- [ ] **Step 5: Run tests and compile**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test compileJava`
Expected: `BUILD SUCCESSFUL`, all tests pass.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/odba/lazyballer/core/VisitorPromptTracker.java src/test/java/com/odba/lazyballer/core/VisitorPromptTrackerTest.java src/main/java/com/odba/lazyballer/LazyBallerClient.java
git commit -m "feat: add VisitorPromptTracker and sync HUD/keybind lifecycle"
```

---

### Task 4: Harden & Test `LazyBallerConfig` (Null-Safety, Legacy v1.0.0 Migration, SLF4J)

**Files:**
- Create: `src/test/java/com/odba/lazyballer/config/LazyBallerConfigTest.java`
- Modify: `src/main/java/com/odba/lazyballer/config/LazyBallerConfig.java`

**Interfaces:**
- Produces:
  - `com.odba.lazyballer.config.LazyBallerConfig`:
    - `public boolean enabled = true`
    - `public static LazyBallerConfig load(Path configPath)`
    - `public static void save(LazyBallerConfig config, Path configPath)`
    - `public static LazyBallerConfig getInstance()`
    - `public static void load()`
    - `public static void save()`

- [ ] **Step 1: Write failing unit tests in `LazyBallerConfigTest.java`**

Cover missing file creation, round-trip save/load, empty file (`0` bytes), `"null"` file, malformed JSON, and legacy v1.0.0 JSON with `instantWarp`/`acceptKeyCode`/`declineKeyCode` (Review Focus item 4):

```java
package com.odba.lazyballer.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LazyBallerConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultConfigWhenFileDoesNotExist() {
        Path configPath = tempDir.resolve("nested/lazyballer.json");
        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
        assertTrue(Files.exists(configPath));
    }

    @Test
    void savesAndLoadsEnabledFlag() {
        Path configPath = tempDir.resolve("lazyballer.json");
        LazyBallerConfig config = new LazyBallerConfig();
        config.enabled = false;
        LazyBallerConfig.save(config, configPath);

        LazyBallerConfig reloaded = LazyBallerConfig.load(configPath);
        assertNotNull(reloaded);
        assertFalse(reloaded.enabled);
    }

    @Test
    void fallsBackToDefaultOnEmptyFile() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
    }

    @Test
    void fallsBackToDefaultOnJsonNullLiteral() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "null", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
    }

    @Test
    void fallsBackToDefaultOnMalformedJson() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, "{ broken json", StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertTrue(config.enabled);
    }

    @Test
    void loadsLegacyV1ConfigPreservingEnabledAndIgnoringRemovedFields() throws Exception {
        Path configPath = tempDir.resolve("lazyballer.json");
        Files.writeString(configPath, """
                {
                  "enabled": false,
                  "instantWarp": true,
                  "acceptKeyCode": 295,
                  "declineKeyCode": 296
                }
                """, StandardCharsets.UTF_8);

        LazyBallerConfig config = LazyBallerConfig.load(configPath);
        assertNotNull(config);
        assertFalse(config.enabled);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test --tests com.odba.lazyballer.config.LazyBallerConfigTest`
Expected: FAIL (`load(Path)` / `save(LazyBallerConfig, Path)` do not exist yet).

- [ ] **Step 3: Implement hardened `LazyBallerConfig`**

In `src/main/java/com/odba/lazyballer/config/LazyBallerConfig.java`:
- Keep `public boolean enabled = true;` and `private static final Logger LOGGER = LoggerFactory.getLogger("lazyballer");` (avoid initializing `FabricLoader.getInstance()` in a static field so unit tests using `load(Path)`/`save(config, Path)` never touch `FabricLoader`!).
- Resolve default path lazily inside `defaultConfigPath()`: `FabricLoader.getInstance().getConfigDir().resolve("lazyballer.json")`.
- `load(Path configPath)`:
  - If `Files.exists(configPath)`: read UTF-8 with `Files.newBufferedReader(configPath, StandardCharsets.UTF_8)`, parse via `GSON.fromJson(reader, LazyBallerConfig.class)`; if `loaded == null`, log warning and return `new LazyBallerConfig()`; on any `Exception`, log warning via `LOGGER.warn(...)` and return `new LazyBallerConfig()`.
  - Else: instantiate default `new LazyBallerConfig()`, call `save(defaults, configPath)`, and return `defaults`.
- `save(LazyBallerConfig config, Path configPath)`:
  - Ensure parent directory exists (`Files.createDirectories`), write UTF-8 JSON via `Files.newBufferedWriter`, log warning via `LOGGER.warn(...)` on `IOException`.
- Keep `getInstance()`, `load()`, and `save()` delegating to `load(defaultConfigPath())` / `save(instance, defaultConfigPath())`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew test`
Expected: `BUILD SUCCESSFUL`, all unit tests across `VisitorMessageParserTest`, `VisitorPromptTrackerTest`, and `LazyBallerConfigTest` pass.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/odba/lazyballer/config/LazyBallerConfig.java src/test/java/com/odba/lazyballer/config/LazyBallerConfigTest.java
git commit -m "fix: harden LazyBallerConfig against null/corrupt/legacy files with tests"
```

---

### Task 5: Polish `LazyBallerConfigScreen` & Add Optional `ModMenuIntegration`

**Files:**
- Modify: `src/main/java/com/odba/lazyballer/gui/LazyBallerConfigScreen.java`
- Create: `src/main/java/com/odba/lazyballer/compat/ModMenuIntegration.java`
- Modify: `src/main/resources/fabric.mod.json`

**Interfaces:**
- Consumes:
  - `LazyBallerConfig.getInstance()`, `LazyBallerConfig.save()` (Task 4)
  - `LazyBallerClient.getAcceptKey()`, `LazyBallerClient.getDeclineKey()`, `LazyBallerClient.clearActivePrompt(Minecraft)` (Task 1 & Task 3)
- Produces:
  - `com.odba.lazyballer.compat.ModMenuIntegration` registered under `"entrypoints": { "modmenu": ["com.odba.lazyballer.compat.ModMenuIntegration"] }`.

- [ ] **Step 1: Finalize `LazyBallerConfigScreen` UX & 26.2/26.3+ safe keybinding**

In `src/main/java/com/odba/lazyballer/gui/LazyBallerConfigScreen.java`:
- Layout 3 main buttons (`LazyBaller: ON/OFF`, `Accept Warp Key: ...`, `Decline Warp Key: ...`) + `Done` button cleanly centered.
- Fix typo to `"> PRESS A KEY <"` (using `Component.literal("> PRESS A KEY <").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)` — no raw `§` codes anywhere in the class!).
- When clicking `acceptKeyButton`: set `bindingAcceptKey = true; bindingDeclineKey = false;`, set `acceptKeyButton` message to `> PRESS A KEY <`, **and** immediately reset `declineKeyButton.setMessage(getDeclineText())` so switching mid-bind never leaves a stuck label. Mirror symmetrically on `declineKeyButton`.
- In `keyPressed(KeyEvent event)`:
  - When `bindingAcceptKey` or `bindingDeclineKey`:
    - `InputConstants.Key pressed = InputConstants.getKey(event);`
    - Cancel if `pressed.equals(InputConstants.getKey("key.keyboard.escape"))`.
    - Otherwise if `!pressed.equals(InputConstants.UNKNOWN)`:
      - Swap if `other.matches(pressed)` using `InputConstants.Key previous = InputConstants.getKey(target.saveString()); other.setKey(previous);`.
      - Call `target.setKey(pressed); KeyMapping.resetMapping();` and `if (this.minecraft != null) this.minecraft.options.save();`.
    - Reset both binding flags and refresh both button labels; return `true`.
- In `extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)`:
  - Call `super.extractRenderState(graphics, mouseX, mouseY, delta);`
  - Draw centered title with full ARGB opaque color `0xFFFFFFFF`.
- In `onClose()`:
  - Call `LazyBallerConfig.save()`.
  - If `!config.enabled`, call `LazyBallerClient.clearActivePrompt(this.minecraft)`.
  - If `this.minecraft != null`, call `this.minecraft.gui.setScreen(this.parent)`.

- [ ] **Step 2: Create `ModMenuIntegration` and register entrypoint**

Create `src/main/java/com/odba/lazyballer/compat/ModMenuIntegration.java`:
- Implements `com.terraformersmc.modmenu.api.ModMenuApi`.
- Overrides `getModConfigScreenFactory()` returning `LazyBallerConfigScreen::new`.

Update `src/main/resources/fabric.mod.json` `entrypoints`:
```json
"entrypoints": {
  "client": [
    "com.odba.lazyballer.LazyBallerClient"
  ],
  "modmenu": [
    "com.odba.lazyballer.compat.ModMenuIntegration"
  ]
}
```

- [ ] **Step 3: Verify build and tests pass**

Run: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew build`
Expected: `BUILD SUCCESSFUL` with all JUnit tests passing.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/odba/lazyballer/gui/LazyBallerConfigScreen.java src/main/java/com/odba/lazyballer/compat/ModMenuIntegration.java src/main/resources/fabric.mod.json
git commit -m "feat: polish config screen keybinding UX and add optional Mod Menu integration"
```

---

### Task 6: Update CI & README + Full Dual-Version (`26.2` & `26.3`) Verification

**Files:**
- Modify: `.github/workflows/build.yml`
- Modify: `README.md`

**Interfaces:**
- Verifies all deliverables from Tasks 1–5 against both Minecraft `26.2` and `26.3`.

- [ ] **Step 1: Update `.github/workflows/build.yml` with `26.2` build + `26.3` compatibility check**

Keep Java `25` setup, run `./gradlew build` (builds `26.2` JAR + runs JUnit 5 tests), upload `build/libs/` artifacts, and add a verification step that runs:
```bash
./gradlew compileJava test -Pminecraft_version=26.3 -Ploader_version=0.20.1 -Pfabric_api_version=0.169.0+26.3 -Pmodmenu_version=21.0.2
```
(Run `compileJava test` on `26.3` AFTER uploading `build/libs/` or in a separate job so the uploaded JAR artifact is always the clean `26.2+` release JAR.)

- [ ] **Step 2: Update `README.md`**

Update `README.md` to accurately reflect LazyBaller 2.0:
- Supports Minecraft `26.2+` (including `26.3+`) on Fabric (Java 25, Fabric Loader `>=0.19.3`, Fabric API; Mod Menu optional).
- `On Key Press` visitor prompt workflow (no Instant Warp / Hypixel-safe explicit key press).
- Configure via `/lazyballer`, Minecraft's `Options → Controls → Key Binds`, or Mod Menu.
- Keep Discord link intact.

- [ ] **Step 3: Run full `26.2` build, `26.3` compile+test check, and bytecode compatibility audit**

Run all three verification commands (Review Focus item 5):

1. Clean `26.2` build & unit tests:
```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build
```
Expected: `BUILD SUCCESSFUL`, tests pass, `build/libs/lazyballer-2.0.0.jar` created.

2. Bytecode audit on the built `26.2` JAR confirming ZERO references to `GLFW`, `KEYSYM`, `KEYBOARD`, or `isKeyDown`, and confirming `fabric.mod.json` & `en_us.json` are bundled:
```bash
jar tf build/libs/lazyballer-2.0.0.jar
for cls in $(jar tf build/libs/lazyballer-2.0.0.jar | grep '\.class$' | sed 's/\.class$//' | tr '/' '.'); do
  javap -cp build/libs/lazyballer-2.0.0.jar -c -p "$cls"
done | grep -E 'org/lwjgl/glfw|InputConstants\$Type\.(KEYSYM|KEYBOARD)|isKeyDown' || echo "BYTECODE AUDIT CLEAN"
```
Expected: `BYTECODE AUDIT CLEAN` (zero matches), and `jar tf` lists `fabric.mod.json`, `assets/lazyballer/lang/en_us.json`, `assets/lazyballer/icon.png`, and no `lazyballer.mixins.json`.

3. Cross-compile & test check against Minecraft `26.3` (proving zero `26.2`-only API usage):
```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew compileJava test \
  -Pminecraft_version=26.3 \
  -Ploader_version=0.20.1 \
  -Pfabric_api_version=0.169.0+26.3 \
  -Pmodmenu_version=21.0.2
```
Expected: `BUILD SUCCESSFUL` with zero compilation errors and all JUnit tests passing.

4. Re-run clean `26.2` build so local `build/libs/lazyballer-2.0.0.jar` ends on the clean `26.2+` artifact:
```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 ./gradlew clean build
```

- [ ] **Step 4: Commit**

```bash
git add .github/workflows/build.yml README.md
git commit -m "ci: add MC 26.3 compatibility verification and update README for 2.0"
```
