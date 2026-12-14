# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.4.1] - 2026-12-13

### Added

- **Inline Storage Hover Inspection:** Hover over any shared storage item or its name in chat (Shulker Boxes, Bundles, Sophisticated Backpacks, Sophisticated Storage packed containers, Create Toolboxes/Packages, or any NeoForge `IItemHandler` container) to view its visual slot grid directly inside the native Minecraft tooltip, including compact counts for overstacked stacks (`> 99`). Controlled by server config `allowStoragePreview` (default `true`).

### Fixed

- **Prevent Chat Packet Disconnect on Overstacked/Modded Containers:** Sanitize item stacks (and nested container/bundle stacks) before embedding them in chat hover packets by clamping Codec counts to `[1, 99]` and pruning unencodable/non-persistent modded `DataComponentType`s, plus pre-flight validation before chat broadcast so sharing backpacks or containers with stacks `> 99` can never trigger `EncoderException: Failed to encode packet 'clientbound/minecraft:disguised_chat'`.

## [1.4.0] - 2026-12-13

### Added

- **`@player` Chat Mentions & Visual Autocomplete:** Type `@` in chat to open a player autocomplete popup with online player faces, highlight `@Player` tags in chat (combinable with `#` item and Pokémon tokens), and notify mentioned players with a top-center HUD alert banner (showing the sender's face and a message preview) plus vanilla ping sound support for clients without the mod.
- **Distinct Top-Center Reveal Animations per Tier:** Redesigned all five prestige tiers (`Emerald`, `Golden`, `Flame`, `Electric`, `Cosmic`) with unique top-center entrance animations — crystals and leaves, solar crowns and laurels, fire wings and magma, 90° circuit traces and plasma coils, and converging comets, constellations, and planetary orbits — paired with synchronized vanilla Minecraft sounds.
- **Chat Heads Compatibility:** Soft-compatibility bridge so server-sent item and Pokémon shares (`ALT+Click`, TrayBar Send, `/flex`) display the sender's player head when Chat Heads is installed, alongside live glyph coordinate capture so inline chat icons always align accurately with Chat Heads (`BEFORE_NAME` and `BEFORE_LINE`) and other chat prefixes.

### Changed

- **Photosensitivity-Safe Top-Center HUD Alerts Enabled by Default:** Removed full-screen and center-screen showcase takeovers (screen dimming, edge vignettes, screen shake, and full-screen flashes). All showcase alerts now stay in the top-center HUD strip and are enabled by default (`chatShowHudShowcase = true`, `chatShowMentionBanner = true`).
- **Balanced Default Server Limits:** Server defaults now enable sensible anti-spam limits out of the box (`cooldownSeconds = 2`, `maxItemsPerMessage = 6`, `maxPlaceholdersPerMessage = 3`, `maxMentionsPerMessage = 3`, `mentionCooldownSeconds = 5`, `showcaseRadiusBlocks = 50`), while `/flex config preset unlimited` (or setting `0`) remains available for private servers.

## [1.3.1] - 2026-12-10

### Changed

- HUD and full-screen showcase animations are off by default for new client configurations. Enable HUD Showcase in the mod's visual settings to see automatic animations and replay them from chat.

## [1.3.0] - 2026-12-10

### Added

- Share Pokémon from party slots 1–6 with `/flex pokemon <slot>` or `#pokemon:<slot>` when Cobblemon 1.8.4 or newer is installed.
- Click a shared Pokémon's name to expand a read-only chat card with a 3D portrait, moves, battle stats, IVs, and EVs. The card displays data from the moment it was shared and uses summary graphics from the installed copy of Cobblemon.
- Share your Pokémon directly from Cobblemon's summary and PC with the same configurable shortcuts as inventory items. Use Alt + left click to send or Alt + right click to add to the selection tray.
- Send the selected Pokémon from the tray or insert their party and PC references into a chat message.

## [1.2.0] - 2026-12-08

### Changed
- **Rebranded to Flex ur Loot (`flexurloot`):** Renamed the mod, mod ID (`itemflex` → `flexurloot`), Java packages (`com.flexurloot`), assets, config files (`flexurloot-client.toml`, `flexurloot-server.toml`), and GitHub repository (`MoonTurtlee/Flex-ur-Loot`) to give the project its own distinct identity.
- **Unified `/flex` Command:** Kept `/flex` as the primary command and enabled `/flex config ...` directly under `/flex` (with `/flexurloot` available as a full alias).
- **Updated UI Screenshots & Docs:** Refreshed the Effects Guide and Visual Settings screenshots and README documentation for **Flex ur Loot**.

## [1.1.0] - 2026-12-08

### Added
- **Unified `#` Chat Item System & Visual Autocomplete:**
  - Typing `#` in chat (including after punctuation like `!#`, `¿#`, or `(#`) opens a live visual autocomplete popup listing your **held item** (`#`), **inventory items** (`#inv:<slot>` with real enchantments/prestige), and the **full item catalog** (`#diamond`, `#modid:item` as clean references without prestige effects).
  - Supports accent-insensitive localized search, `Tab` / `↑↓` + `Enter` / mouse click selection, and `Esc` to dismiss.
- **Zero-Dependency EMI & JEI Compatibility:**
  - `ALT + Left Click` on any item in **EMI** or **JEI** sidebars or recipe screens inserts `#<item> ` straight into chat (intercepted via `InputEvent.MouseButton.Pre` so EMI's `MouseMixin` never swallows the click).
  - Automatically lifts the bottom TrayBar cleanly above EMI's live `Search EMI...` widget and JEI's bottom overlay so they never overlap.
- **TrayBar Insert-to-Chat (`#`) Button:** Insert queued items directly into the chat input as `#inv:<slot>` / `#<item>` tokens to write text around them.
- **Reset Confirmation Dialog:** Clicking **Reset** in Visual Settings now opens a confirmation screen before restoring default settings.
- **GitHub Showcase Screenshots:** Added 7 in-game `1600×900` screenshots in `docs/screenshots/` and embedded gallery in `README.md`.

### Changed
- **Multi-Item Chat Formatting:** Messages containing 2 or more item tags now render **icons only** (no names), while single-item messages keep `<icon> <Name>`.
- **Removed Legacy Placeholders:** Removed `[item]` and `[i]` in favor of the unified `#` syntax.
- **Polished Client Defaults:** Refined default TrayBar visible slots (`6`), background opacity (`78%`), vertical margin (`8px`), and slot highlight opacity (`28%`) while keeping `chatIconSize` at `8px`.

### Fixed
- **Smooth Chat Fade-Out:** Inline 3D item icons, stack counts, durability bars, enchantment glint, and animated chat effects now fade out smoothly in sync with Minecraft's chat line alpha instead of lingering opaque until cut-off.
- **TrayBar Z-Order:** Raised interactive TrayBar rendering to `z = 260` so container/creative tab icons never bleed through TrayBar buttons on compact screen layouts.

## [1.0.0] - 2026-12-08

### Added
- **Inline Chat Item Sharing:** Share items from any inventory, chest, shulker box, ender chest, or modded container as rendered inline chat icons with full Minecraft 1.21.1 `DataComponents` hover tooltips.
  - `ALT + Left Click` (rebindable) shares a single item immediately with its icon and styled name.
  - `ALT + Right Click` (rebindable) queues multiple items in the floating TrayBar to send together as icons (`Enter` or `Send`).
  - `[item]` / `[i]` chat placeholders and `/flex` / `/flex` commands for sharing the held item.
- **Automatic Prestige Tier System (6 Tiers & 50 Variations):**
  - Scores items automatically based on base item/material tier, enchantment levels & treasure enchants (ignoring curses), armor trims (`Silence` & `Netherite` bonuses), valuable stacks, shulker/bundle contents, and soft-compatibility support for popular NeoForge 1.21.1 mod ecosystems.
  - Progressive HUD animations (`Normal` → `Emerald Glint` → `Golden Aura` → `Inferno Flame` → `Electric Shock` → `Cosmic Void` full-screen supernova) with 10 randomized visual variations per animated tier synchronized across nearby players.
  - Click any flexed item in chat to replay its animation locally from anywhere in the world.
- **In-Game Prestige Guide (`/flex guide` / `/flex guide`):** Interactive guide displaying all 6 animated tiers, scoring breakdown, and a live score inspector for the currently held item.
- **Visual Client Config & Live Server OP Commands:**
  - 3-tab in-game visual settings screen (*Mods → Flex ur Loot → Config*) with live preview for Chat, TrayBar, and Inventory slot highlights.
  - OP-only live server configuration commands (`/flex config list | get | set | preset <unlimited|public> | reset`) and OP effect testing (`/flex <effect> [1-10]`).
- **Broad Compatibility & Performance:** Supports NeoForge `21.1.0+` on Minecraft `1.21.1` with an optional network channel, O(1) chat line caching, batched GPU rendering, and cached primitive configs.
