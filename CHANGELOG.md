# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-08

### Added
- **Inline Chat Item Sharing:** Share items from any inventory, chest, shulker box, ender chest, or modded container as rendered inline chat icons with full Minecraft 1.21.1 `DataComponents` hover tooltips.
  - `ALT + Left Click` (rebindable) shares a single item immediately with its icon and styled name.
  - `ALT + Right Click` (rebindable) queues multiple items in the floating TrayBar to send together as icons (`Enter` or `Send`).
  - `[item]` / `[i]` chat placeholders and `/flex` / `/itemflex` commands for sharing the held item.
- **Automatic Prestige Tier System (6 Tiers & 50 Variations):**
  - Scores items automatically based on base item/material tier, enchantment levels & treasure enchants (ignoring curses), armor trims (`Silence` & `Netherite` bonuses), valuable stacks, shulker/bundle contents, and soft-compatibility support for popular NeoForge 1.21.1 mod ecosystems.
  - Progressive HUD animations (`Normal` → `Emerald Glint` → `Golden Aura` → `Inferno Flame` → `Electric Shock` → `Cosmic Void` full-screen supernova) with 10 randomized visual variations per animated tier synchronized across nearby players.
  - Click any flexed item in chat to replay its animation locally from anywhere in the world.
- **In-Game Prestige Guide (`/flex guide` / `/itemflex guide`):** Interactive guide displaying all 6 animated tiers, scoring breakdown, and a live score inspector for the currently held item.
- **Visual Client Config & Live Server OP Commands:**
  - 3-tab in-game visual settings screen (*Mods → ItemFlex → Config*) with live preview for Chat, TrayBar, and Inventory slot highlights.
  - OP-only live server configuration commands (`/itemflex config list | get | set | preset <unlimited|public> | reset`) and OP effect testing (`/flex <effect> [1-10]`).
- **Broad Compatibility & Performance:** Supports NeoForge `21.1.0+` on Minecraft `1.21.1` with an optional network channel, O(1) chat line caching, batched GPU rendering, and cached primitive configs.
