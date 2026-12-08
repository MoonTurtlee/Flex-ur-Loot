# ItemFlex

A lightweight **Minecraft 1.21.1 (NeoForge `21.1.0+`)** mod that lets players share items from any inventory or container directly in chat as inline rendered icons with full hover tooltips, automatic prestige effects, and tiered HUD animations.

## Features

- **Inline Chat Item Sharing**
  - **`ALT + Left Click`** *(rebindable)* on any slot in an inventory, chest, shulker box, ender chest, or modded container to share that item immediately with its icon and name.
  - **`ALT + Right Click`** *(rebindable)* to select multiple items in the floating TrayBar and send them together in a single message (`Enter` or `Send`).
  - Preserves all Minecraft 1.21.1 item components (enchantments, armor trims, custom names, lore, shulker/bundle contents, and modded item data) without moving or consuming items.
- **Chat Placeholders & Commands**
  - Type **`[item]`** or **`[i]`** in any chat message to insert your held item.
  - **`/flex`** or **`/itemflex`** — share the item currently held in your hand.
  - **`/flex guide`** or **`/itemflex guide`** — open the in-game Prestige Guide, including a live score inspector for the item in your hand.
- **Automatic Prestige System & Visual Effects**
  - Items are scored automatically based on base item/material tier, enchantment levels & treasure enchants, armor trims, valuable stacks, shulker/bundle contents, and modded item stats.
  - **50 randomized visual variations** (10 per animated tier), synchronized across nearby players when a single item is shared.
  - **Left-click** any flexed item in chat to replay its animation locally from anywhere in the world.

| Tier | Score | Chat & HUD Animation | Examples |
| :--- | :---: | :--- | :--- |
| **Normal** | `0–19` | Chat icon only | Basic blocks, iron gear, unenchanted diamond |
| **Emerald Glint** | `20–39` | Top HUD Ribbon | Enchanted diamond, Totem, empty Shulker, base Netherite |
| **Golden Aura** | `40–61` | Upper HUD Medallion | Elytra, Trident, Conduit, Nether Star, rare Trims, Wind Burst III |
| **Inferno Flame** | `62–84` | Inferno Crest | Beacon, Enchanted Golden Apple, Heavy Core, maxed Elytra |
| **Electric Shock** | `85–109` | Storm Crest | Mace, Silence Trim, Netherite Block, god-roll Netherite |
| **Cosmic Void** | `110+` | Full-Screen Supernova | Dragon Egg, maxed Mace, 6-max or Silence+Netherite armor |

## Configuration

### Client (*Mods → ItemFlex → Config* / `config/itemflex-client.toml`)
- **Chat:** icon size (`6–12px`), stack count, durability bar, chat effects toggle, HUD showcase toggle.
- **TrayBar:** visibility, top/bottom position, margin, visible slot count (`1–12`), `+N` overflow badge, accent color, opacity, border, stack count, and durability bar.
- **Inventory:** slot highlight toggle, style (`Border & Fill`, `Border Only`, `Fill Only`), color, fill opacity, and UI click sounds.

### Server (`<world>/serverconfig/itemflex-server.toml` or OP Commands)
Operators (permission level 2) or the server console can view and edit server settings live without restarting:

- `/itemflex config list` — list all server settings.
- `/itemflex config get <option>` — inspect a single option.
- `/itemflex config set <option> <value>` — update and save immediately (`cooldownSeconds`, `allowMultiItemFlex`, `maxItemsPerMessage`, `enableChatPlaceholder`, `maxPlaceholdersPerMessage`, `allowFlexEffects`, `allowFlexShowcase`, `showcaseRadiusBlocks`).
- `/itemflex config preset <unlimited|public>` (or `/itemflex config reset`) — apply unlimited defaults or public multiplayer server limits.
- `/flex <effect> [1-10]` or `/itemflex <effect> [1-10]` — trigger a specific effect and optional variation (`1–10`) on the held item (OP only).

## Building from Source

Requires **Java 21**.

```bash
./gradlew build
```

The compiled JAR is generated in `build/libs/`.
