package com.flexurloot.flex;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Soft-compatibility prestige scoring for popular NeoForge 1.21.1 ecosystems
 * (Cobblemon, Mega Showdown, Only Bottle Caps, GymBadges, Create, TFMG, CBC, Aeronautics,
 * Expeditions, ShieldGrid, The Aether, Deeper and Darker, BetterEnd, Sophisticated Backpacks/Storage).
 *
 * Uses pure registry IDs with zero hard mod dependencies and caches results per Item instance in O(1).
 */
final class ModdedItemPrestige {
    private static final ConcurrentHashMap<Item, Integer> SCORE_CACHE = new ConcurrentHashMap<>(64);

    // Exact namespace:path overrides for iconic mod items
    private static final Map<String, Integer> EXACT_SCORES = Map.ofEntries(
            // --- Cobblemon ---
            Map.entry("cobblemon:master_ball", 115),
            Map.entry("cobblemon:ancient_origin_ball", 115),
            Map.entry("cobblemon:cherish_ball", 88),
            Map.entry("cobblemon:beast_ball", 66),
            Map.entry("cobblemon:park_ball", 44),
            Map.entry("cobblemon:sport_ball", 44),
            Map.entry("cobblemon:safari_ball", 44),
            Map.entry("cobblemon:ability_patch", 72),
            Map.entry("cobblemon:ability_capsule", 42),
            Map.entry("cobblemon:lucky_egg", 46),
            Map.entry("cobblemon:exp_share", 44),
            Map.entry("cobblemon:relic_coin_sack", 48),
            Map.entry("cobblemon:relic_coin_pouch", 24),
            Map.entry("cobblemon:destiny_knot", 32),
            Map.entry("cobblemon:leftovers", 36),
            Map.entry("cobblemon:life_orb", 34),
            Map.entry("cobblemon:choice_band", 36),
            Map.entry("cobblemon:choice_specs", 36),
            Map.entry("cobblemon:choice_scarf", 36),
            Map.entry("cobblemon:assault_vest", 34),
            Map.entry("cobblemon:heavy_duty_boots", 32),
            Map.entry("cobblemon:focus_sash", 28),
            Map.entry("cobblemon:rocky_helmet", 30),
            Map.entry("cobblemon:flame_orb", 28),
            Map.entry("cobblemon:toxic_orb", 28),
            Map.entry("cobblemon:rare_candy", 10),
            Map.entry("cobblemon:max_revive", 14),
            Map.entry("cobblemon:full_restore", 14),
            Map.entry("cobblemon:dragon_scale", 26),
            Map.entry("cobblemon:prism_scale", 26),
            Map.entry("cobblemon:reaper_cloth", 26),
            Map.entry("cobblemon:electirizer", 26),
            Map.entry("cobblemon:magmarizer", 26),
            Map.entry("cobblemon:dubious_disc", 28),
            Map.entry("cobblemon:upgrade", 24),

            // --- Create Core ---
            Map.entry("create:creative_motor", 125),
            Map.entry("create:creative_crate", 125),
            Map.entry("create:creative_blaze_cake", 125),
            Map.entry("create:creative_fluid_tank", 125),
            Map.entry("create:handheld_worldshaper", 125),
            Map.entry("create:netherite_diving_helmet", 48),
            Map.entry("create:netherite_diving_boots", 46),
            Map.entry("create:netherite_backtank", 52),
            Map.entry("create:copper_diving_helmet", 22),
            Map.entry("create:copper_diving_boots", 20),
            Map.entry("create:copper_backtank", 24),
            Map.entry("create:wand_of_symmetry", 46),
            Map.entry("create:extendo_grip", 40),
            Map.entry("create:potato_cannon", 36),
            Map.entry("create:precision_mechanism", 18),
            Map.entry("create:blaze_cake", 14),

            // --- Create: TFMG ---
            Map.entry("tfmg:circuit_board", 44),
            Map.entry("tfmg:steel_mechanism", 30),
            Map.entry("tfmg:lithium_charge", 24),
            Map.entry("tfmg:spark_plug", 20),
            Map.entry("tfmg:heavy_plate", 16),
            Map.entry("tfmg:quad_potato_cannon", 56),
            Map.entry("tfmg:flamethrower", 52),
            Map.entry("tfmg:electric_motor", 42),
            Map.entry("tfmg:radial_engine", 50),
            Map.entry("tfmg:turbine_engine", 58),

            // --- Create Big Cannons ---
            Map.entry("createbigcannons:nethersteel_block", 64),
            Map.entry("createbigcannons:nethersteel_ingot", 22),

            // --- Create Expeditions ---
            Map.entry("create_expeditions:portable_rift", 88),
            Map.entry("create_expeditions:liquid_rift_bucket", 72),

            // --- The Aether ---
            Map.entry("aether:sun_altar", 76),
            Map.entry("aether:life_shard", 66),
            Map.entry("aether:valkyrie_cape", 66),
            Map.entry("aether:invisibility_cloak", 64),
            Map.entry("aether:regeneration_stone", 64),
            Map.entry("aether:hammer_of_kingbdogz", 62),
            Map.entry("aether:lightning_sword", 60),
            Map.entry("aether:holy_sword", 58),
            Map.entry("aether:vampire_blade", 60),
            Map.entry("aether:flaming_sword", 58),
            Map.entry("aether:phoenix_bow", 58),
            Map.entry("aether:valkyrie_lance", 58),
            Map.entry("aether:cloud_staff", 56),
            Map.entry("aether:pig_slayer", 48),
            Map.entry("aether:golden_feather", 46),
            Map.entry("aether:iron_bubble", 46),

            // --- Deeper and Darker ---
            Map.entry("deeperdarker:heart_of_the_deep", 68),
            Map.entry("deeperdarker:soul_elytra", 76),
            Map.entry("deeperdarker:sonorous_staff", 68),
            Map.entry("deeperdarker:reinforced_echo_shard", 36),
            Map.entry("deeperdarker:warden_carapace", 32),

            // --- BetterEnd ---
            Map.entry("betterend:aeternium_block", 92),
            Map.entry("betterend:aeternium_ingot", 32),
            Map.entry("betterend:elytra_crystalite", 76),
            Map.entry("betterend:elytra_armored", 68),
            Map.entry("betterend:eternal_crystal", 64),
            Map.entry("betterend:terminite_block", 58),
            Map.entry("betterend:terminite_ingot", 20),

            // --- Sophisticated Backpacks / Storage ---
            Map.entry("sophisticatedbackpacks:netherite_backpack", 46),
            Map.entry("sophisticatedbackpacks:diamond_backpack", 28),
            Map.entry("sophisticatedbackpacks:gold_backpack", 20),
            Map.entry("sophisticatedbackpacks:stack_upgrade_omega_tier", 88),
            Map.entry("sophisticatedbackpacks:stack_upgrade_tier_4", 52),
            Map.entry("sophisticatedbackpacks:stack_upgrade_tier_3", 32),
            Map.entry("sophisticatedstorage:stack_upgrade_omega_tier", 88),
            Map.entry("sophisticatedstorage:stack_upgrade_tier_4", 52),
            Map.entry("sophisticatedstorage:stack_upgrade_tier_3", 32)
    );

    private ModdedItemPrestige() {
    }

    static int evaluateModdedBaseScore(Item item) {
        Integer cached = SCORE_CACHE.get(item);
        if (cached != null) {
            return cached;
        }
        int computed = computeScore(item);
        SCORE_CACHE.put(item, computed);
        return computed;
    }

    private static int computeScore(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return 0;
        }
        String ns = id.getNamespace();
        if ("minecraft".equals(ns)) {
            return 0;
        }

        String fullId = id.toString();
        Integer exact = EXACT_SCORES.get(fullId);
        if (exact != null) {
            return exact;
        }

        String path = id.getPath();

        // --- GymBadges (all 19 original badges) ---
        if ("gymbadges".equals(ns)) {
            return 48;
        }

        // --- Only Bottle Caps (Hyper Training) ---
        if (ns.contains("bottle_cap") || ns.contains("bottlecap") || path.contains("bottle_cap")) {
            if (path.contains("gold") || path.contains("master") || path.contains("hyper")) {
                return 88;
            }
            return 38;
        }

        // --- Mega Showdown / Navas ZA Megas / Legendary Monuments ---
        if ("mega_showdown".equals(ns) || ns.contains("mega") || ns.contains("legendarymonuments") || ns.contains("legendary_monuments")) {
            if (path.contains("omni_ring") || path.contains("azure_flute") || path.contains("gs_ball")) {
                return 92;
            }
            if (path.contains("mega_bracelet") || path.contains("mega_ring") || path.contains("key_stone")
                    || path.contains("tera_orb") || path.contains("dynamax_band") || path.contains("z_power_ring")
                    || path.contains("z_ring") || path.contains("rusted_sword") || path.contains("rusted_shield")
                    || path.contains("prison_bottle") || path.contains("red_orb") || path.contains("blue_orb")
                    || path.contains("jade_orb") || path.contains("griseous") || path.contains("adamant_crystal")
                    || path.contains("lustrous_globe") || path.contains("reins_of_unity") || path.contains("dna_splicers")
                    || path.contains("solarizer") || path.contains("lunarizer") || path.contains("reveal_glass")
                    || path.contains("rainbow_wing") || path.contains("silver_wing") || path.contains("clear_bell")
                    || path.contains("tidal_bell")) {
                return 70;
            }
            if (path.endsWith("ite") || path.contains("mega_stone") || path.endsWith("ium_z") || path.contains("z_crystal")) {
                return 46;
            }
            if (path.contains("tera_shard")) {
                return 16;
            }
        }

        // --- The Aether gear families ---
        if ("aether".equals(ns)) {
            if (path.startsWith("valkyrie_") || path.startsWith("phoenix_") || path.startsWith("neptune_")) {
                return 52;
            }
            if (path.startsWith("obsidian_") || path.startsWith("gravitite_")) {
                return 36;
            }
            if (path.endsWith("_key")) {
                return 44; // Bronze / Silver / Gold Dungeon keys
            }
        }

        // --- Deeper and Darker gear ---
        if ("deeperdarker".equals(ns)) {
            if (path.startsWith("warden_")) {
                return 48;
            }
            if (path.startsWith("resonarium_")) {
                return 30;
            }
        }

        // --- BetterEnd gear ---
        if ("betterend".equals(ns)) {
            if (path.startsWith("aeternium_")) {
                return 46;
            }
            if (path.startsWith("terminite_")) {
                return 28;
            }
            if (path.startsWith("crystalite_")) {
                return 42;
            }
        }

        // --- Create Big Cannons / Radars / Missiles / Vestalihy / ShieldGrid / Aeronautics / Expeditions ---
        if ("shieldgrid".equals(ns)) {
            if (path.contains("shield") || path.contains("generator") || path.contains("core")) {
                return 64;
            }
        }
        if ("createbigcannons".equals(ns) || ns.startsWith("cbc")) {
            if (path.contains("nethersteel")) {
                return 44;
            }
            if (path.contains("rotary") || path.contains("rocket") || path.contains("torpedo")) {
                return 48;
            }
        }
        if ("create_expeditions".equals(ns)) {
            if (path.contains("rift") || path.contains("jump")) {
                return 68;
            }
        }
        if (ns.contains("aeronautics") || ns.contains("toolgun")) {
            if (path.contains("toolgun") || path.contains("gravity")) {
                return 64;
            }
            if (path.contains("gyro") || path.contains("helm") || path.contains("propeller")) {
                return 34;
            }
        }
        if ("createradars".equals(ns) || "createmissiles".equals(ns) || "vestalihy".equals(ns)) {
            if (path.contains("warhead") || path.contains("missile") || path.contains("atgm") || path.contains("ptur")) {
                return 52;
            }
            if (path.contains("radar") || path.contains("controller") || path.contains("monitor")) {
                return 40;
            }
        }

        // --- Sophisticated Storage tiered containers ---
        if ("sophisticatedstorage".equals(ns)) {
            if (path.contains("netherite_")) {
                return 44;
            }
            if (path.contains("diamond_")) {
                return 26;
            }
            if (path.contains("shulker")) {
                return 24;
            }
        }

        return 0;
    }
}
