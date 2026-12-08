package com.flexurloot.flex;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Evaluates the true endgame prestige of an ItemStack based on real Minecraft 1.21.1 progression:
 * unenchanted base item/material tier, enchantment level quality & treasure enchants (ignoring curses),
 * armor trims (e.g. Silence / Netherite), valuable stack wealth, shulker/bundle contents, and modded rarity/attributes.
 */
public final class ItemPrestigeEvaluator {
    public static final int THRESHOLD_EMERALD = 20;
    public static final int THRESHOLD_GOLDEN = 40;
    public static final int THRESHOLD_FLAME = 62;
    public static final int THRESHOLD_ELECTRIC = 85;
    public static final int THRESHOLD_COSMIC = 110;

    private static final Reference2IntOpenHashMap<Item> BASE_ITEM_SCORES = createBaseItemScores();

    private static Reference2IntOpenHashMap<Item> createBaseItemScores() {
        Reference2IntOpenHashMap<Item> m = new Reference2IntOpenHashMap<>(80, 0.5F);
        m.defaultReturnValue(-1);

        // Mythic & Trophy Endgame
        m.put(Items.DRAGON_EGG, 140);
        m.put(Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE, 90);
        m.put(Items.NETHERITE_BLOCK, 88);
        m.put(Items.MACE, 86);
        m.put(Items.HEAVY_CORE, 76);
        m.put(Items.ENCHANTED_GOLDEN_APPLE, 68);
        m.put(Items.BEACON, 64);
        m.put(Items.NETHER_STAR, 58);
        m.put(Items.DRAGON_HEAD, 52);

        // Late-Game Treasures & Gear
        m.put(Items.ELYTRA, 42);
        m.put(Items.CONDUIT, 42);
        m.put(Items.TRIDENT, 40);
        m.put(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 36);
        m.put(Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE, 44);
        m.put(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE, 42);
        m.put(Items.VEX_ARMOR_TRIM_SMITHING_TEMPLATE, 42);
        m.put(Items.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE, 40);
        m.put(Items.EYE_ARMOR_TRIM_SMITHING_TEMPLATE, 38);
        m.put(Items.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE, 38);
        m.put(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE, 36);
        m.put(Items.HEART_OF_THE_SEA, 34);
        m.put(Items.RECOVERY_COMPASS, 34);
        m.put(Items.WITHER_SKELETON_SKULL, 34);

        // Netherite Gear & Ingot
        m.put(Items.NETHERITE_SWORD, 32);
        m.put(Items.NETHERITE_PICKAXE, 32);
        m.put(Items.NETHERITE_AXE, 32);
        m.put(Items.NETHERITE_SHOVEL, 30);
        m.put(Items.NETHERITE_HOE, 32);
        m.put(Items.NETHERITE_HELMET, 32);
        m.put(Items.NETHERITE_CHESTPLATE, 32);
        m.put(Items.NETHERITE_LEGGINGS, 32);
        m.put(Items.NETHERITE_BOOTS, 32);
        m.put(Items.NETHERITE_INGOT, 28);
        m.put(Items.ANCIENT_DEBRIS, 18);
        m.put(Items.NETHERITE_SCRAP, 18);

        // Mid-to-Late Game Milestones
        m.put(Items.OMINOUS_TRIAL_KEY, 28);
        m.put(Items.SNIFFER_EGG, 28);
        m.put(Items.MUSIC_DISC_OTHERSIDE, 30);
        m.put(Items.MUSIC_DISC_PIGSTEP, 30);
        m.put(Items.MUSIC_DISC_RELIC, 28);
        m.put(Items.MUSIC_DISC_CREATOR, 30);
        m.put(Items.MUSIC_DISC_PRECIPICE, 28);
        m.put(Items.TOTEM_OF_UNDYING, 24);
        m.put(Items.DIAMOND_BLOCK, 22);
        m.put(Items.GOLDEN_APPLE, 16);
        m.put(Items.EMERALD_BLOCK, 14);
        m.put(Items.ECHO_SHARD, 14);
        m.put(Items.TURTLE_HELMET, 16);

        // Diamond Gear & Materials
        m.put(Items.DIAMOND_SWORD, 14);
        m.put(Items.DIAMOND_PICKAXE, 14);
        m.put(Items.DIAMOND_AXE, 14);
        m.put(Items.DIAMOND_SHOVEL, 12);
        m.put(Items.DIAMOND_HOE, 12);
        m.put(Items.DIAMOND_HELMET, 14);
        m.put(Items.DIAMOND_CHESTPLATE, 14);
        m.put(Items.DIAMOND_LEGGINGS, 14);
        m.put(Items.DIAMOND_BOOTS, 14);
        m.put(Items.DIAMOND_HORSE_ARMOR, 20);
        m.put(Items.DIAMOND, 8);
        m.put(Items.TRIAL_KEY, 12);
        m.put(Items.BREEZE_ROD, 10);
        m.put(Items.END_CRYSTAL, 16);
        m.put(Items.ENDER_CHEST, 16);
        m.put(Items.SHULKER_SHELL, 14);
        m.put(Items.BOW, 6);
        m.put(Items.CROSSBOW, 6);
        m.put(Items.SHIELD, 4);
        return m;
    }

    private ItemPrestigeEvaluator() {
    }

    public static FlexEffect evaluateEffect(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FlexEffect.NONE;
        }
        int score = evaluateScore(stack, 0);
        if (score >= THRESHOLD_COSMIC) {
            return FlexEffect.COSMIC;
        }
        if (score >= THRESHOLD_ELECTRIC) {
            return FlexEffect.ELECTRIC;
        }
        if (score >= THRESHOLD_FLAME) {
            return FlexEffect.FLAME;
        }
        if (score >= THRESHOLD_GOLDEN) {
            return FlexEffect.GOLDEN;
        }
        if (score >= THRESHOLD_EMERALD) {
            return FlexEffect.EMERALD;
        }
        return FlexEffect.NONE;
    }

    public static int evaluateScore(ItemStack stack) {
        return evaluateScore(stack, 0);
    }

    private static int evaluateScore(ItemStack stack, int depth) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }

        int baseScore = evaluateBaseItemScore(stack);
        int total = baseScore;

        // Valuable stack wealth multiplier (only for genuinely valuable items, never cobblestone/dirt)
        if (baseScore >= 8 && stack.getCount() > 1) {
            double countFactor = Math.log(stack.getCount()) / Math.log(2.0); // 0 at 1, 3 at 8, 4 at 16, 6 at 64
            total += (int) Math.round(countFactor * Math.min(baseScore * 0.42, 16.0));
        }

        // Enchantment depth & quality (active enchants + stored book enchants)
        total += evaluateEnchantments(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        total += evaluateEnchantments(stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));

        // Armor trim prestige
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim != null) {
            total += evaluateArmorTrim(trim);
        }

        // Subtle signature bonus for custom-named items (only meaningful if item already has real value)
        if (stack.has(DataComponents.CUSTOM_NAME) && total >= 14) {
            total += 3;
        }

        // Modded / custom attribute powerhouse bonus (e.g. modded weapons > 10 damage or armor > 8)
        total += evaluateCustomAttributes(stack, baseScore);

        // Filled Shulker Boxes & Bundles reflect the wealth inside (capped recursion depth)
        if (depth < 2) {
            total += evaluateContainerWealth(stack, depth + 1);
        }

        return total;
    }

    private static int evaluateBaseItemScore(ItemStack stack) {
        Item item = stack.getItem();
        int explicit = BASE_ITEM_SCORES.getInt(item);
        if (explicit >= 0) {
            return explicit;
        }

        // Shulker boxes (all 17 vanilla colors + modded ShulkerBoxBlock subclasses)
        if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            return 24;
        }

        // Other smithing templates / trims
        if (stack.is(ItemTags.TRIM_TEMPLATES)) {
            return 24;
        }

        // Soft-compat scoring for modded ecosystems + UNENCHANTED base rarity (never bumped by 1 enchant!)
        int moddedScore = ModdedItemPrestige.evaluateModdedBaseScore(item);
        Rarity baseRarity = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
        int rarityScore = switch (baseRarity) {
            case EPIC -> 68;
            case RARE -> 38;
            case UNCOMMON -> 18;
            case COMMON -> 0;
        };
        return Math.max(moddedScore, rarityScore);
    }

    private static int evaluateEnchantments(ItemEnchantments enchantments) {
        if (enchantments == null || enchantments.isEmpty()) {
            return 0;
        }

        int score = 0;
        int maxedNonCurseCount = 0;

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int level = entry.getIntValue();
            if (level <= 0) {
                continue;
            }

            // Curses never grant flex prestige
            if (holder.is(Enchantments.BINDING_CURSE) || holder.is(Enchantments.VANISHING_CURSE)) {
                continue;
            }

            int maxLevel = Math.max(1, holder.value().getMaxLevel());
            if (level > maxLevel) {
                // Over-leveled / illegal / modded super-enchant
                score += 14 + Math.min(40, (level - maxLevel) * 6);
                maxedNonCurseCount++;
            } else if (maxLevel == 1) {
                score += 7;
                maxedNonCurseCount++;
            } else {
                double ratio = (double) level / (double) maxLevel;
                int levelScore = (int) Math.round(3.0 + 6.5 * ratio);
                if (level == maxLevel) {
                    if (maxLevel >= 4) {
                        levelScore += 1;
                    }
                    maxedNonCurseCount++;
                }
                score += levelScore;
            }

            // Treasure / endgame-exclusive enchantment bonuses
            if (holder.is(Enchantments.MENDING)) {
                score += 6;
            } else if (holder.is(Enchantments.SOUL_SPEED)) {
                score += 5;
            } else if (holder.is(Enchantments.SWIFT_SNEAK)) {
                score += 6 + (level >= 3 ? 6 : 0);
            } else if (holder.is(Enchantments.WIND_BURST)) {
                score += 12 + (level >= 3 ? 18 : (level == 2 ? 7 : 0));
            }
        }

        // God-roll synergy bonus for stacking multiple maxed-out enchantments on one item
        if (maxedNonCurseCount >= 6) {
            score += 24;
        } else if (maxedNonCurseCount >= 5) {
            score += 16;
        } else if (maxedNonCurseCount >= 4) {
            score += 8;
        }

        return score;
    }

    private static int evaluateArmorTrim(ArmorTrim trim) {
        int score = 10;
        if (trim.pattern().is(TrimPatterns.SILENCE)) {
            score += 20;
        }
        if (trim.material().is(TrimMaterials.NETHERITE)) {
            score += 14;
        }
        return score;
    }

    private static int evaluateCustomAttributes(ItemStack stack, int baseScore) {
        // Only add extra points for modded/custom super-items exceeding vanilla Netherite stats
        if (baseScore >= 32) {
            return 0;
        }
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (modifiers.modifiers().isEmpty()) {
            return 0;
        }

        double attackDamage = 0.0;
        double armor = 0.0;
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.slot() == EquipmentSlotGroup.MAINHAND) {
                attackDamage += entry.modifier().amount();
            } else if (entry.attribute().is(Attributes.ARMOR)) {
                armor += entry.modifier().amount();
            }
        }

        int bonus = 0;
        if (attackDamage >= 11.0) {
            bonus += (int) Math.min(48, Math.round((attackDamage - 8.0) * 5.0));
        }
        if (armor >= 9.0) {
            bonus += (int) Math.min(40, Math.round((armor - 7.0) * 6.0));
        }
        return bonus;
    }

    private static int evaluateContainerWealth(ItemStack stack, int nextDepth) {
        int containedValue = 0;
        int topItemScore = 0;

        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            for (ItemStack inner : container.nonEmptyItems()) {
                int innerScore = evaluateScore(inner, nextDepth);
                topItemScore = Math.max(topItemScore, innerScore);
                containedValue += innerScore;
            }
        }

        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (ItemStack inner : bundle.items()) {
                int innerScore = evaluateScore(inner, nextDepth);
                topItemScore = Math.max(topItemScore, innerScore);
                containedValue += innerScore;
            }
        }

        if (containedValue <= 0) {
            return 0;
        }
        // Blend the single best treasure inside + cumulative vault wealth
        return Math.min(115, (int) Math.round(topItemScore * 0.55 + Math.sqrt(containedValue) * 2.8));
    }
}
