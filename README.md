# Flex ur Loot

A lightweight **Minecraft 1.21.1 (NeoForge `21.1.0+`)** mod that lets players share items from any inventory or container directly in chat as inline rendered icons with full hover tooltips, automatic prestige effects, and tiered HUD animations.

![Flex ur Loot Cosmic Void Showcase](docs/screenshots/01-cosmic-showcase.png)

## Features

- **Inline Chat Item Sharing & Requests**
  - **`ALT + Left Click`** *(rebindable)* on any slot in an inventory, chest, shulker box, ender chest, or modded container to share that item immediately with its icon and name.
  - **`ALT + Left Click`** on any item in **EMI** or **JEI** (sidebars or recipe screens) to insert its `#item` reference directly into chat.
  - **`ALT + Right Click`** *(rebindable)* to select multiple items in the floating TrayBar — click **`Send`** (`Enter`) to flex them together, or click **`#`** to insert them into chat and write text around them.
  - Messages with **1 item** show `<icon> <Name>`; messages with **2 or more items** display **icons only** for a clean, compact chat layout.
  - Inline icons, stack counts, durability bars, and chat effects fade smoothly in lockstep with Minecraft's chat fade-out.
  - Preserves all Minecraft 1.21.1 item components (enchantments, armor trims, custom names, lore, shulker/bundle contents, and modded item data) without moving or consuming items.
  - Hover over shared Shulker Boxes, Bundles, Sophisticated Backpacks, Sophisticated Storage containers, or other modded storage items in chat to inspect their slot grid directly inside the native item tooltip.
- **Unified `#` Chat Autocomplete & Commands**
  - Type **`#`** in chat (including after punctuation like `!#`, `¿#`, or `(#`) to open a visual autocomplete popup searching both **your inventory** (`#` held item, `#inv:<slot>` with real enchants & prestige) and the **full item catalog** (`#diamond`, `#create:precision_mechanism` as clean references without prestige effects).
  - Type **`@`** in chat to open a player mention autocomplete popup with online player faces, highlight `@Player` mentions in chat (combinable with `#` item/Pokémon tokens), and alert mentioned players with a top-center HUD banner and ping sound.
  - **`/flex`** or **`/flexurloot`** — share the item currently held in your hand.
  - **`/flex guide`** or **`/flexurloot guide`** — open the in-game Prestige Guide, including a live score inspector for the item in your hand.
- **Pokémon Chat Cards**
  - With Cobblemon 1.8.4 or newer, type **`/flex pokemon 1`** or put **`#pokemon:1`** in a chat message. Use positions 1–6 to choose a Pokémon from your party.
  - In the Cobblemon summary or PC, use **`ALT + Left Click`** on your Pokémon to share it. Use **`ALT + Right Click`** to select Pokémon for the tray, then press **`Enter`** or click **Send**. Click **`#`** to insert the selection into a chat message.
  - Open the chat and click the Pokémon's name to expand its 3D portrait, moves, and stats. The card shows its stats at the time it was shared.
  - Chat cards use summary graphics from the installed copy of Cobblemon.
- **Automatic Prestige System & Visual Effects**
  - Items are scored automatically based on base item/material tier, enchantment levels & treasure enchants, armor trims, valuable stacks, shulker/bundle contents, and modded item stats.
  - Compact, photosensitivity-safe **top-center HUD alerts** (enabled by default) display 50 animation variations across 5 distinct visual families (`Emerald`, `Golden`, `Flame`, `Electric`, `Cosmic`) using vanilla Minecraft sounds when nearby players share items. Left-click a flexed item in chat to replay its animation locally.

| Tier | Score | Chat & HUD Animation | Examples |
| :--- | :---: | :--- | :--- |
| **Normal** | `0–19` | Chat icon only | Basic blocks, iron gear, unenchanted diamond |
| **Emerald Glint** | `20–39` | Top HUD Ribbon (Crystals & Leaves) | Enchanted diamond, Totem, empty Shulker, base Netherite |
| **Golden Aura** | `40–61` | Golden HUD Ribbon (Crowns & Laurels) | Elytra, Trident, Conduit, Nether Star, rare Trims, Wind Burst III |
| **Inferno Flame** | `62–84` | Flame HUD Ribbon (Phoenix Wings & Embers) | Beacon, Enchanted Golden Apple, Heavy Core, maxed Elytra |
| **Electric Shock** | `85–109` | Electric HUD Ribbon (90° Circuits & Coils) | Mace, Silence Trim, Netherite Block, god-roll Netherite |
| **Cosmic Void** | `110+` | ★ Cosmic HUD Ribbon (Comets, Orbits & Constellations) | Dragon Egg, maxed Mace, 6-max or Silence+Netherite armor |

## Screenshots

| Electric Shock HUD Showcase | Inline Chat Items & Multi-Item Icons |
| :---: | :---: |
| ![Electric Shock Showcase](docs/screenshots/02-electric-showcase.png) | ![Chat Items](docs/screenshots/03-chat-items.png) |

| Unified `#` Chat Autocomplete (Inventory + Catalog) | Floating TrayBar + EMI Compatibility |
| :---: | :---: |
| ![Chat Autocomplete](docs/screenshots/04-chat-autocomplete.png) | ![TrayBar and EMI](docs/screenshots/05-traybar-emi.png) |

| In-Game Prestige Guide (`/flex guide`) | Visual Settings & Live Preview |
| :---: | :---: |
| ![Prestige Guide](docs/screenshots/06-prestige-guide.png) | ![Visual Settings](docs/screenshots/07-visual-config.png) |

## Configuration

### Client (*Mods → Flex ur Loot → Config* / `config/flexurloot-client.toml`)
- **Chat:** icon size (`6–12px`, default `8px`), stack count, durability bar, chat effects toggle, top HUD alerts (`chatShowHudShowcase`, on by default), mention ping sound, and top mention alert banner.
- **TrayBar:** visibility, top/bottom position (auto-avoids EMI/JEI bottom search bars), margin, visible slot count (`1–12`), `+N` overflow badge, accent color, opacity, border, stack count, and durability bar.
- **Inventory:** slot highlight toggle, style (`Border & Fill`, `Border Only`, `Fill Only`), color, fill opacity, and UI click sounds.
- Includes a live preview card and a confirmation prompt on **Reset** to prevent accidental resets.

### Server (`<world>/serverconfig/flexurloot-server.toml` or OP Commands)
Operators (permission level 2) or the server console can view and edit server settings live without restarting:

- `/flex config list` — list all server settings.
- `/flex config get <option>` — inspect a single option.
- `/flex config set <option> <value>` — update and save immediately (`cooldownSeconds`, `allowMultiItemFlex`, `maxItemsPerMessage`, `enableChatPlaceholder`, `maxPlaceholdersPerMessage`, `allowFlexEffects`, `allowFlexShowcase`, `allowStoragePreview`, `showcaseRadiusBlocks`, `enableChatMentions`, `maxMentionsPerMessage`, `mentionCooldownSeconds`).
- `/flex config preset <default|public|unlimited>` (or `/flex config reset`) — apply balanced default server limits (`cooldown=2s`, `maxItems=6`, `maxPlaceholders=3`, `maxMentions=3`, `mentionCooldown=5s`, `radius=50`) or unlimited limits.
- `/flex <effect> [1-10]` or `/flexurloot <effect> [1-10]` — trigger a specific effect and optional variation (`1–10`) on the held item (OP only).

## Building from Source

Requires **Java 21**.

```bash
./gradlew build
```

The compiled JAR is generated in `build/libs/`.
