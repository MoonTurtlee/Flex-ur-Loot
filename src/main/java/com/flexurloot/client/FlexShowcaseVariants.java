package com.flexurloot.client;

import com.flexurloot.flex.FlexEffect;
import com.flexurloot.network.FlexShowcasePayload;

/**
 * 50 handcrafted visual variations (10 per prestige showcase tier: EMERALD, GOLDEN, FLAME, ELECTRIC, COSMIC).
 * Every variant combines a distinct curated palette, geometry parameters, custom emblem, subtle sound pitch,
 * and a dedicated visual choreography pattern so repeated flexes always feel fresh and polished.
 */
public final class FlexShowcaseVariants {
    public static final int COUNT = FlexShowcasePayload.VARIANT_COUNT;

    public record Spec(
            int index,
            String id,
            int bgTintRgb,
            int outerRgb,
            int midRgb,
            int coreRgb,
            int accentRgb,
            int secondaryRgb,
            int sparkRgb,
            int rayCount,
            float rayLengthScale,
            float raySpeed,
            int ringCount,
            float pitchOffset,
            String emblemLeft,
            String emblemRight
    ) {
    }

    // ==================== 10 EMERALD VARIATIONS (Compact Top HUD Toast) ====================
    private static final Spec[] EMERALD = {
            // 0: Classic Emerald — smooth orbit stars & single diagonal sheen
            new Spec(0, "classic_emerald", 0x061611, 0x10B981, 0x34D399, 0xA7F3D0, 0x2EE59D, 0x6EE7B7, 0xA7F3D0, 0, 1.0F, 1.0F, 0, 0.00F, "◆ ", ""),
            // 1: Jade Mist — twin outward sheen waves + rising jade motes
            new Spec(1, "jade_mist", 0x051814, 0x059669, 0x2DD4BF, 0xCCFBF1, 0x34D399, 0x5EEAD4, 0xCCFBF1, 0, 1.0F, 1.0F, 0, 0.05F, "❖ ", ""),
            // 2: Mint Prism — corner diamond flash stars + icy mint glow
            new Spec(2, "mint_prism", 0x071917, 0x14B8A6, 0x5EEAD4, 0xE6FFFA, 0x5EEAD4, 0x99F6E4, 0xFFFFFF, 4, 0.9F, 0.6F, 0, 0.10F, "✧ ", ""),
            // 3: Aurora Leaf — figure-8 Lissajous orbiting sparkles with teal accents
            new Spec(3, "aurora_leaf", 0x051519, 0x0D9488, 0x22D3EE, 0xA5F3FC, 0x2EE59D, 0x38BDF8, 0xA7F3D0, 0, 1.0F, 1.0F, 0, -0.05F, "✦ ", ""),
            // 4: Viridian Pulse — double expanding mini-ring ripple behind the icon
            new Spec(4, "viridian_pulse", 0x06180E, 0x16A34A, 0x4ADE80, 0xDCFCE7, 0x4ADE80, 0x86EFAC, 0xBBF7D0, 0, 1.0F, 1.0F, 2, 0.03F, "◈ ", ""),
            // 5: Crystal Sprout — 6 delicate rotating crystal facet beams behind the icon
            new Spec(5, "crystal_sprout", 0x071A13, 0x10B981, 0x6EE7B7, 0xFFFFFF, 0x6EE7B7, 0xA7F3D0, 0xFFFFFF, 6, 1.0F, 0.7F, 1, 0.08F, "◇ ", ""),
            // 6: Forest Dew — gentle falling luminous dewdrops across the ribbon
            new Spec(6, "forest_dew", 0x08190B, 0x15803D, 0x84CC16, 0xECFCCB, 0x4ADE80, 0xBEF264, 0xECFCCB, 0, 1.0F, 1.0F, 0, -0.08F, "✿ ", ""),
            // 7: Beryl Gleam — rapid double diagonal shimmer sweep across the ribbon
            new Spec(7, "beryl_gleam", 0x05171A, 0x0891B2, 0x34D399, 0xD1FAE5, 0x2DD4BF, 0x67E8F9, 0xE0F2FE, 0, 1.0F, 1.0F, 0, 0.12F, "❖ ", ""),
            // 8: Malachite Crest — pulsing vertical emerald light pillar + gold-flecked stars
            new Spec(8, "malachite_crest", 0x06140F, 0x047857, 0x10B981, 0xFEF08A, 0x10B981, 0xFDE047, 0xFEF08A, 2, 1.0F, 0.0F, 0, -0.04F, "◆ ", ""),
            // 9: Spring Nova — vibrant arrival star burst + double border shimmer
            new Spec(9, "spring_nova", 0x071A10, 0x22C55E, 0x86EFAC, 0xFFFFFF, 0x4ADE80, 0xA7F3D0, 0xFFFFFF, 8, 0.85F, 0.9F, 1, 0.06F, "✦ ", "")
    };

    // ==================== 10 GOLDEN VARIATIONS (Upper-Center Radiant Medallion) ====================
    private static final Spec[] GOLDEN = {
            // 0: Solar Crown — classic 8 sun-rays, 1 golden ring, diagonal glint, 14 orbiting stars
            new Spec(0, "solar_crown", 0x090A10, 0xD97706, 0xFFB703, 0xFFF7C2, 0xFFD166, 0xFFF3B0, 0xFFF6B0, 8, 1.00F, 0.36F, 1, 0.00F, "✧ ", " ✧"),
            // 1: Imperial Halo — 12 fine counter-rotating rays (6+6) + twin pulse rings
            new Spec(1, "imperial_halo", 0x0C0906, 0xB45309, 0xF59E0B, 0xFEF9C3, 0xFBBF24, 0xFDE68A, 0xFFFFFF, 12, 1.05F, 0.44F, 2, 0.05F, "♛ ", " ♛"),
            // 2: Sunburst Flare — bright arrival sun flash + radial outward gold stardust
            new Spec(2, "sunburst_flare", 0x0D0A04, 0xEA580C, 0xFACC15, 0xFFFFFF, 0xFDE047, 0xFED7AA, 0xFEF08A, 10, 1.12F, -0.40F, 1, 0.09F, "☀ ", " ☀"),
            // 3: Gilded Eclipse — continuous luminous golden corona ring + orbiting crescent stars
            new Spec(3, "gilded_eclipse", 0x0B0805, 0x92400E, 0xD97706, 0xFEF3C7, 0xF59E0B, 0xFFFBEB, 0xFDE68A, 6, 0.92F, 0.25F, 1, -0.06F, "◐ ", " ◑"),
            // 4: Amber Blossom — 10 softly breathing petal beams + rising honey-gold pollen motes
            new Spec(4, "amber_blossom", 0x0E0806, 0xC2410C, 0xFB923C, 0xFFEDD5, 0xFDBA74, 0xFDE047, 0xFEF3C7, 10, 0.96F, 0.28F, 1, 0.03F, "✿ ", " ✿"),
            // 5: Celestial Aureole — crisp 4-point cathedral cross beams + diamond-white constellation stars
            new Spec(5, "celestial_aureole", 0x090A12, 0xCA8A04, 0xFDE047, 0xFFFFFF, 0xFEF08A, 0xE0F2FE, 0xFFFFFF, 4, 1.25F, 0.14F, 2, 0.11F, "✦ ", " ✦"),
            // 6: Midas Cascade — vivid bullion gold + gentle downward shower of golden sparks
            new Spec(6, "midas_cascade", 0x0A0904, 0xA16207, 0xEAB308, 0xFEF9C3, 0xFACC15, 0xFDE047, 0xFEF08A, 8, 0.95F, -0.32F, 1, -0.04F, "◆ ", " ◆"),
            // 7: Champagne Prism — rose-gold & warm ivory + double tilted elliptical star orbits
            new Spec(7, "champagne_prism", 0x10080C, 0xBE185D, 0xF59E0B, 0xFFF1F2, 0xFBBF24, 0xFBCFE8, 0xFFF1F2, 8, 1.00F, 0.34F, 1, 0.07F, "❖ ", " ❖"),
            // 8: Pharaoh Radiance — deep ochre + blazing gold 6-ray sunburst + double diagonal glints
            new Spec(8, "pharaoh_radiance", 0x0C0803, 0x9A3412, 0xF59E0B, 0xFEF08A, 0xF59E0B, 0xFDE047, 0xFFFFFF, 6, 1.15F, 0.48F, 2, -0.08F, "◈ ", " ◈"),
            // 9: Dawn Crest — wide horizontal golden horizon flare + soaring sunrise sparkles
            new Spec(9, "dawn_crest", 0x0E080A, 0xDB2777, 0xF59E0B, 0xFEF9C3, 0xFCD34D, 0xFDA4AF, 0xFEF08A, 8, 1.08F, 0.22F, 1, 0.04F, "✧ ", " ✧")
    };

    // ==================== 10 FLAME VARIATIONS (Elevated-Center Inferno Crest — Non-Fullscreen) ====================
    private static final Spec[] FLAME = {
            // 0: Inferno Crest — classic crimson/orange/yellow, 10 flickering rays, 2 rings, rising embers
            new Spec(0, "inferno_crest", 0x090A10, 0xC91818, 0xFF6D00, 0xFFF4A8, 0xFF9F1C, 0xE63946, 0xFFF7A8, 10, 1.00F, 0.42F, 2, 0.00F, "✦ ", " ✦"),
            // 1: Solar Forge — molten gold-orange + white-hot core, 12 rapid forge rays, radial spark shower
            new Spec(1, "solar_forge", 0x0C0804, 0xD9480F, 0xFF922B, 0xFFFFFF, 0xFFC078, 0xFFE066, 0xFFF9DB, 12, 1.06F, 0.54F, 2, 0.08F, "⚒ ", " ⚒"),
            // 2: Crimson Blaze — deep ruby-crimson + scarlet vortex embers spiraling upward
            new Spec(2, "crimson_blaze", 0x100406, 0x991B1B, 0xEF4444, 0xFECACA, 0xF87171, 0xDC2626, 0xFEE2E2, 10, 1.05F, -0.50F, 2, -0.06F, "◆ ", " ◆"),
            // 3: Soulfire Ember — iconic Minecraft Nether Soul Fire (cyan-blue + ghostly white core)
            new Spec(3, "soulfire_ember", 0x040B14, 0x0369A1, 0x06B6D4, 0xECFEFF, 0x38BDF8, 0x22D3EE, 0xCFFAFE, 10, 1.08F, 0.36F, 2, 0.14F, "❖ ", " ❖"),
            // 4: Magma Surge — obsidian-red + volcanic orange heavy glowing magma droplets + triple pulse rings
            new Spec(4, "magma_surge", 0x110502, 0x7F1D1D, 0xEA580C, 0xFED7AA, 0xFB923C, 0xDC2626, 0xFDBA74, 8, 0.96F, 0.30F, 3, -0.10F, "◈ ", " ◈"),
            // 5: Phoenix Plume — blazing magenta-orange + sweeping symmetrical flame wings left & right!
            new Spec(5, "phoenix_plume", 0x12050B, 0xBE123C, 0xF97316, 0xFEF08A, 0xFB7185, 0xFBBF24, 0xFEF9C3, 10, 1.18F, 0.25F, 2, 0.06F, "✧ ", " ✧"),
            // 6: Wildfire Spiral — bright amber + scarlet twin helical fire streams spiraling outward
            new Spec(6, "wildfire_spiral", 0x0E0603, 0xB91C1C, 0xF59E0B, 0xFEF3C7, 0xFBBF24, 0xEF4444, 0xFEF08A, 12, 1.00F, 0.62F, 2, 0.04F, "✦ ", " ✦"),
            // 7: Cinder Storm — vermilion + hot yellow wind-swept diagonal ember gusts
            new Spec(7, "cinder_storm", 0x0F0604, 0xC2410C, 0xFB923C, 0xFEF08A, 0xF97316, 0xFACC15, 0xFEF9C3, 8, 1.10F, -0.45F, 1, 0.02F, "» ", " «"),
            // 8: Dragonfire Aura — mystical violet-crimson flame + star-tipped rose embers
            new Spec(8, "dragonfire_aura", 0x110410, 0x86198F, 0xE11D48, 0xFCE7F3, 0xF43F5E, 0xE879F9, 0xFBCFE8, 10, 1.06F, 0.44F, 2, -0.04F, "✦ ", " ✦"),
            // 9: Superheated Core — incandescent yellow-white core + blazing orange sunburst + fast triple rings
            new Spec(9, "superheated_core", 0x0E0902, 0xEA580C, 0xFACC15, 0xFFFFFF, 0xFDE047, 0xFF6B00, 0xFFFFFF, 14, 1.14F, 0.58F, 3, 0.10F, "☀ ", " ☀")
    };

    // ==================== 10 ELECTRIC VARIATIONS (Near-Center High-Voltage Storm — Semi-Fullscreen) ====================
    private static final Spec[] ELECTRIC = {
            // 0: High-Voltage Storm — classic deep blue + neon cyan + white, 12 counter-rotating rays, 5 radial bolts
            new Spec(0, "high_voltage", 0x090A10, 0x0066AA, 0x00D4FF, 0xF2FFFF, 0x56E8FF, 0xFFFFFF, 0x56E8FF, 12, 1.00F, 0.58F, 2, 0.00F, "⚡ ", " ⚡"),
            // 1: Tesla Coil — electric indigo + vivid cyan + double continuous plasma coil rings
            new Spec(1, "tesla_coil", 0x070716, 0x4338CA, 0x22D3EE, 0xECFEFF, 0x38BDF8, 0x818CF8, 0xA5F3FC, 12, 1.04F, -0.62F, 2, 0.06F, "⚡ ", " ⚡"),
            // 2: Stormbreaker — sky-blue + storm-silver + dramatic overhead downward lightning strikes from top edge!
            new Spec(2, "stormbreaker", 0x050B14, 0x0284C7, 0x7DD3FC, 0xFFFFFF, 0x7DD3FC, 0xE0F2FE, 0xFFFFFF, 10, 1.10F, 0.42F, 2, -0.08F, "⚡ ", " ⚡"),
            // 3: Ion Surge — turquoise-aqua + electric mint + triple expanding ion shockwaves
            new Spec(3, "ion_surge", 0x041214, 0x0D9488, 0x2DD4BF, 0xF0FDFA, 0x5EEAD4, 0x38BDF8, 0xCCFBF1, 12, 1.06F, 0.50F, 3, 0.10F, "◈ ", " ◈"),
            // 4: Arc Reactor — sapphire + blinding white symmetrical 8-spoke geometric plasma lattice
            new Spec(4, "arc_reactor", 0x040918, 0x1D4ED8, 0x3B82F6, 0xFFFFFF, 0x60A5FA, 0x93C5FD, 0xDBEAFE, 8, 1.15F, 0.30F, 3, 0.04F, "◎ ", " ◎"),
            // 5: Static Overdrive — cobalt + electric violet-cyan + crackling perimeter chain-lightning ring!
            new Spec(5, "static_overdrive", 0x0A0618, 0x6D28D9, 0x06B6D4, 0xF5F3FF, 0x38BDF8, 0xC084FC, 0xE9D5FF, 12, 0.98F, 0.72F, 2, 0.12F, "⚡ ", " ⚡"),
            // 6: Cyber Pulse — neon teal + ice blue + wide horizontal plasma energy slash across the HUD!
            new Spec(6, "cyber_pulse", 0x041116, 0x0891B2, 0x06B6D4, 0xECFEFF, 0x22D3EE, 0xA5F3FC, 0xFFFFFF, 10, 1.18F, -0.45F, 2, 0.08F, "» ", " «"),
            // 7: Thunderhead — deep storm-navy + blazing GOLDEN-WHITE lightning bolts!
            new Spec(7, "thunderhead", 0x0A0A14, 0x1E3A8A, 0xFACC15, 0xFFFFFF, 0xFDE047, 0x93C5FD, 0xFEF9C3, 12, 1.08F, 0.52F, 2, -0.10F, "⚡ ", " ⚡"),
            // 8: Magnetic Vortex — cyan + ultramarine + twin tilted elliptical electric orbital trails!
            new Spec(8, "magnetic_vortex", 0x040A18, 0x2563EB, 0x00E5FF, 0xF0F9FF, 0x38BDF8, 0x60A5FA, 0xBAE6FD, 12, 1.02F, 0.64F, 2, 0.02F, "❖ ", " ❖"),
            // 9: Plasma Cascade — crystal azure + 16 razor-thin high-frequency beams + dense crisscrossing arcs
            new Spec(9, "plasma_cascade", 0x050E1A, 0x0369A1, 0x38BDF8, 0xFFFFFF, 0x7DD3FC, 0xFFFFFF, 0xE0F2FE, 16, 1.12F, -0.68F, 3, 0.14F, "✦ ", " ✦")
    };

    // ==================== 10 COSMIC VARIATIONS (ONLY True Full-Screen Supernova) ====================
    private static final Spec[] COSMIC = {
            // 0: Cosmic Supernova — classic violet/magenta/cyan, 16 god-rays, 3 rings, dual 3D orbital rings
            new Spec(0, "cosmic_supernova", 0x060114, 0x5A189A, 0xE056FD, 0xFFFFFF, 0xF48CFF, 0x72EFDD, 0xFF6BFF, 16, 1.00F, 0.24F, 3, 0.00F, "✦ ✧ ", " ✧ ✦"),
            // 1: Andromeda Spiral — royal indigo + rose-violet + starlight gold, 4-arm spinning galactic spiral!
            new Spec(1, "andromeda_spiral", 0x050418, 0x312E81, 0xA855F7, 0xFEF9C3, 0xFDE047, 0xC084FC, 0xFEF08A, 16, 1.05F, 0.30F, 3, 0.04F, "✧ ✦ ", " ✦ ✧"),
            // 2: Astral Quasar — abyssal blue + blazing cyan + twin relativistic polar jets + horizontal disk flare!
            new Spec(2, "astral_quasar", 0x020618, 0x1E3A8A, 0x06B6D4, 0xFFFFFF, 0x38BDF8, 0xE0F2FE, 0x7DD3FC, 12, 1.12F, 0.18F, 3, 0.08F, "✦ ⚡ ", " ⚡ ✦"),
            // 3: Ender Singularity — Minecraft End theme! Obsidian void + Ender purple + Chorus magenta + End-Crystal cyan
            new Spec(3, "ender_singularity", 0x080112, 0x4C1D95, 0x9333EA, 0xF3E8FF, 0xD946EF, 0x5EEAD4, 0xE879F9, 14, 1.02F, -0.32F, 3, -0.06F, "◈ ✦ ", " ✦ ◈"),
            // 4: Aurora Borealis — midnight teal + shimmering emerald-cyan & violet cosmic sky curtains!
            new Spec(4, "aurora_borealis", 0x021016, 0x0F766E, 0x2EE59D, 0xECFEFF, 0x34D399, 0xC084FC, 0x6EE7B7, 14, 1.06F, 0.20F, 2, 0.06F, "✧ ❖ ", " ❖ ✧"),
            // 5: Eclipse Nova — velvet crimson-violet + blazing solar-gold corona ring + dramatic eclipse halo!
            new Spec(5, "eclipse_nova", 0x10020A, 0x881337, 0xF59E0B, 0xFFFBEB, 0xFBBF24, 0xFB7185, 0xFDE047, 16, 1.08F, 0.26F, 3, -0.08F, "◐ ✦ ", " ✦ ◑"),
            // 6: Nebula Prism — deep plum + pink-magenta + sky-cyan + TRIPLE tilted 3D orbital rings!
            new Spec(6, "nebula_prism", 0x0D0216, 0x86198F, 0xEC4899, 0xFFFFFF, 0xF472B6, 0x38BDF8, 0xFBCFE8, 16, 1.00F, -0.28F, 3, 0.10F, "✦ ❖ ", " ❖ ✦"),
            // 7: Starfall Sovereign — midnight navy + sapphire + silver-white full-screen diagonal METEOR SHOWER!
            new Spec(7, "starfall_sovereign", 0x030718, 0x1E40AF, 0x60A5FA, 0xFFFFFF, 0x93C5FD, 0xFFFFFF, 0xDBEAFE, 12, 1.15F, 0.16F, 2, 0.05F, "★ ✧ ", " ✧ ★"),
            // 8: Void Ascension — deep amethyst + electric orchid + vertical sky-to-floor ASCENSION PILLAR!
            new Spec(8, "void_ascension", 0x0A0218, 0x6B21A8, 0xD946EF, 0xFFFFFF, 0xE879F9, 0x22D3EE, 0xF5D0FE, 14, 1.04F, 0.22F, 3, -0.04F, "▲ ✦ ", " ✦ ▲"),
            // 9: Celestial Crown — obsidian-gold + royal violet + 20 imperial star-beams + golden-violet constellation!
            new Spec(9, "celestial_crown", 0x0A0614, 0x5B21B6, 0xF59E0B, 0xFFFFFF, 0xFDE047, 0xC084FC, 0xFEF08A, 20, 1.12F, 0.28F, 3, 0.02F, "♛ ✦ ", " ✦ ♛")
    };

    private FlexShowcaseVariants() {
    }

    public static Spec get(FlexEffect effect, int variantIndex) {
        int idx = Math.floorMod(variantIndex, COUNT);
        return switch (effect) {
            case EMERALD -> EMERALD[idx];
            case GOLDEN -> GOLDEN[idx];
            case FLAME -> FLAME[idx];
            case ELECTRIC -> ELECTRIC[idx];
            case COSMIC -> COSMIC[idx];
            default -> EMERALD[0];
        };
    }
}
