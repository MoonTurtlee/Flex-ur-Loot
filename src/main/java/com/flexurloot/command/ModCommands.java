package com.flexurloot.command;

import com.flexurloot.compat.CobblemonCompat;
import com.flexurloot.config.FlexUrLootServerConfig;
import com.flexurloot.flex.FlexEffect;
import com.flexurloot.flex.FlexPokemonSharing;
import com.flexurloot.flex.FlexUrLootService;
import com.flexurloot.network.FlexShowcasePayload;
import com.flexurloot.network.OpenGuidePayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ModCommands {
    private static final int OP_PERMISSION_LEVEL = 2;

    private ModCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildFlexCommand("flex", true));
        dispatcher.register(buildFlexCommand("flexurloot", true));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildFlexCommand(String literal, boolean includeConfig) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(literal)
                .executes(ctx -> executeFlex(ctx, FlexEffect.AUTO))
                .then(Commands.literal("guide").executes(ModCommands::executeGuide));

        if (includeConfig) {
            root.then(buildConfigCommand());
        }

        if (CobblemonCompat.isAvailable()) {
            root.then(Commands.literal("pokemon")
                    .then(Commands.argument("slot", IntegerArgumentType.integer(1, FlexPokemonSharing.PARTY_SIZE))
                            .executes(ctx -> FlexPokemonSharing.sharePartySlot(
                                    ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "slot")
                            ))));
        }

        root.then(Commands.argument("effect", StringArgumentType.word())
                .requires(source -> source.hasPermission(OP_PERMISSION_LEVEL))
                .suggests(ModCommands::suggestEffects)
                .executes(ctx -> executeFlex(ctx, FlexEffect.fromId(StringArgumentType.getString(ctx, "effect")), -1))
                .then(Commands.argument("variant", IntegerArgumentType.integer(1, FlexShowcasePayload.VARIANT_COUNT))
                        .executes(ctx -> executeFlex(
                                ctx,
                                FlexEffect.fromId(StringArgumentType.getString(ctx, "effect")),
                                IntegerArgumentType.getInteger(ctx, "variant") - 1
                        ))));

        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildConfigCommand() {
        LiteralArgumentBuilder<CommandSourceStack> getNode = Commands.literal("get");
        LiteralArgumentBuilder<CommandSourceStack> setNode = Commands.literal("set");

        registerIntOption(
                getNode, setNode, "cooldownSeconds", 0, Integer.MAX_VALUE,
                FlexUrLootServerConfig::getCooldownSeconds,
                v -> {
                    FlexUrLootServerConfig.COOLDOWN_SECONDS.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowMultiItemFlex",
                FlexUrLootServerConfig::isMultiItemFlexAllowed,
                v -> {
                    FlexUrLootServerConfig.ALLOW_MULTI_ITEM_FLEX.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "maxItemsPerMessage", 0, Integer.MAX_VALUE,
                FlexUrLootServerConfig::getMaxItemsPerMessage,
                v -> {
                    FlexUrLootServerConfig.MAX_ITEMS_PER_MESSAGE.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "enableChatPlaceholder",
                FlexUrLootServerConfig::isChatPlaceholderEnabled,
                v -> {
                    FlexUrLootServerConfig.ENABLE_CHAT_PLACEHOLDER.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "maxPlaceholdersPerMessage", 0, Integer.MAX_VALUE,
                FlexUrLootServerConfig::getMaxPlaceholdersPerMessage,
                v -> {
                    FlexUrLootServerConfig.MAX_PLACEHOLDERS_PER_MESSAGE.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowFlexEffects",
                FlexUrLootServerConfig::isFlexEffectsAllowed,
                v -> {
                    FlexUrLootServerConfig.ALLOW_FLEX_EFFECTS.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowFlexShowcase",
                FlexUrLootServerConfig::isFlexShowcaseAllowed,
                v -> {
                    FlexUrLootServerConfig.ALLOW_FLEX_SHOWCASE.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "showcaseRadiusBlocks", 1, 1000,
                FlexUrLootServerConfig::getShowcaseRadiusBlocks,
                v -> {
                    FlexUrLootServerConfig.SHOWCASE_RADIUS_BLOCKS.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "enableChatMentions",
                FlexUrLootServerConfig::isChatMentionsEnabled,
                v -> {
                    FlexUrLootServerConfig.ENABLE_CHAT_MENTIONS.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "maxMentionsPerMessage", 0, Integer.MAX_VALUE,
                FlexUrLootServerConfig::getMaxMentionsPerMessage,
                v -> {
                    FlexUrLootServerConfig.MAX_MENTIONS_PER_MESSAGE.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "mentionCooldownSeconds", 0, Integer.MAX_VALUE,
                FlexUrLootServerConfig::getMentionCooldownSeconds,
                v -> {
                    FlexUrLootServerConfig.MENTION_COOLDOWN_SECONDS.set(v);
                    FlexUrLootServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowStoragePreview",
                FlexUrLootServerConfig::isStoragePreviewAllowed,
                v -> {
                    FlexUrLootServerConfig.ALLOW_STORAGE_PREVIEW.set(v);
                    FlexUrLootServerConfig.save();
                }
        );

        LiteralArgumentBuilder<CommandSourceStack> presetNode = Commands.literal("preset")
                .then(Commands.literal("default").executes(ctx -> applyPreset(ctx, true)))
                .then(Commands.literal("public").executes(ctx -> applyPreset(ctx, true)))
                .then(Commands.literal("unlimited").executes(ctx -> applyPreset(ctx, false)));

        return Commands.literal("config")
                .requires(source -> source.hasPermission(OP_PERMISSION_LEVEL))
                .executes(ModCommands::executeConfigList)
                .then(Commands.literal("list").executes(ModCommands::executeConfigList))
                .then(getNode)
                .then(setNode)
                .then(presetNode)
                .then(Commands.literal("reset").executes(ctx -> applyPreset(ctx, true)));
    }

    private static void registerIntOption(
            LiteralArgumentBuilder<CommandSourceStack> getNode,
            LiteralArgumentBuilder<CommandSourceStack> setNode,
            String key,
            int min,
            int max,
            IntSupplier getter,
            IntConsumer setter
    ) {
        getNode.then(Commands.literal(key).executes(ctx -> {
            if (!ensureServerConfigLoaded(ctx.getSource())) {
                return 0;
            }
            int value = getter.getAsInt();
            ctx.getSource().sendSuccess(() -> formatGetMessage(key, String.valueOf(value), ChatFormatting.AQUA), false);
            return value;
        }));

        setNode.then(Commands.literal(key)
                .then(Commands.argument("value", IntegerArgumentType.integer(min, max))
                        .executes(ctx -> {
                            if (!ensureServerConfigLoaded(ctx.getSource())) {
                                return 0;
                            }
                            int value = IntegerArgumentType.getInteger(ctx, "value");
                            setter.accept(value);
                            ctx.getSource().sendSuccess(() -> formatSetMessage(key, String.valueOf(value), ChatFormatting.AQUA), true);
                            return 1;
                        })));
    }

    private static void registerBoolOption(
            LiteralArgumentBuilder<CommandSourceStack> getNode,
            LiteralArgumentBuilder<CommandSourceStack> setNode,
            String key,
            BooleanSupplier getter,
            Consumer<Boolean> setter
    ) {
        getNode.then(Commands.literal(key).executes(ctx -> {
            if (!ensureServerConfigLoaded(ctx.getSource())) {
                return 0;
            }
            boolean value = getter.getAsBoolean();
            ChatFormatting color = value ? ChatFormatting.GREEN : ChatFormatting.RED;
            ctx.getSource().sendSuccess(() -> formatGetMessage(key, String.valueOf(value), color), false);
            return value ? 1 : 0;
        }));

        setNode.then(Commands.literal(key)
                .then(Commands.argument("value", BoolArgumentType.bool())
                        .executes(ctx -> {
                            if (!ensureServerConfigLoaded(ctx.getSource())) {
                                return 0;
                            }
                            boolean value = BoolArgumentType.getBool(ctx, "value");
                            setter.accept(value);
                            ChatFormatting color = value ? ChatFormatting.GREEN : ChatFormatting.RED;
                            ctx.getSource().sendSuccess(() -> formatSetMessage(key, String.valueOf(value), color), true);
                            return 1;
                        })));
    }

    private static int executeConfigList(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!ensureServerConfigLoaded(source)) {
            return 0;
        }

        MutableComponent header = Component.translatableWithFallback(
                "message.flexurloot.config.list_header",
                "Flex ur Loot Server Config:"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

        source.sendSuccess(() -> header, false);
        sendConfigLine(source, "cooldownSeconds", String.valueOf(FlexUrLootServerConfig.getCooldownSeconds()), ChatFormatting.AQUA);
        sendConfigLine(source, "allowMultiItemFlex", String.valueOf(FlexUrLootServerConfig.isMultiItemFlexAllowed()),
                FlexUrLootServerConfig.isMultiItemFlexAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "maxItemsPerMessage", String.valueOf(FlexUrLootServerConfig.getMaxItemsPerMessage()), ChatFormatting.AQUA);
        sendConfigLine(source, "enableChatPlaceholder", String.valueOf(FlexUrLootServerConfig.isChatPlaceholderEnabled()),
                FlexUrLootServerConfig.isChatPlaceholderEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "maxPlaceholdersPerMessage", String.valueOf(FlexUrLootServerConfig.getMaxPlaceholdersPerMessage()), ChatFormatting.AQUA);
        sendConfigLine(source, "allowFlexEffects", String.valueOf(FlexUrLootServerConfig.isFlexEffectsAllowed()),
                FlexUrLootServerConfig.isFlexEffectsAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "allowFlexShowcase", String.valueOf(FlexUrLootServerConfig.isFlexShowcaseAllowed()),
                FlexUrLootServerConfig.isFlexShowcaseAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "showcaseRadiusBlocks", String.valueOf(FlexUrLootServerConfig.getShowcaseRadiusBlocks()), ChatFormatting.AQUA);
        sendConfigLine(source, "enableChatMentions", String.valueOf(FlexUrLootServerConfig.isChatMentionsEnabled()),
                FlexUrLootServerConfig.isChatMentionsEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "maxMentionsPerMessage", String.valueOf(FlexUrLootServerConfig.getMaxMentionsPerMessage()), ChatFormatting.AQUA);
        sendConfigLine(source, "mentionCooldownSeconds", String.valueOf(FlexUrLootServerConfig.getMentionCooldownSeconds()), ChatFormatting.AQUA);
        sendConfigLine(source, "allowStoragePreview", String.valueOf(FlexUrLootServerConfig.isStoragePreviewAllowed()),
                FlexUrLootServerConfig.isStoragePreviewAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        return 1;
    }

    private static int applyPreset(CommandContext<CommandSourceStack> ctx, boolean publicPreset) {
        CommandSourceStack source = ctx.getSource();
        if (!ensureServerConfigLoaded(source)) {
            return 0;
        }

        if (publicPreset) {
            FlexUrLootServerConfig.applyDefaultPreset();
            source.sendSuccess(() -> Component.translatableWithFallback(
                    "message.flexurloot.config.preset_public",
                    "Applied Flex ur Loot default server limits (cooldown=2s, maxItems=6, maxPlaceholders=3, maxMentions=3, mentionCooldown=5s, radius=50)."
            ).withStyle(ChatFormatting.GREEN), true);
        } else {
            FlexUrLootServerConfig.applyUnlimitedPreset();
            source.sendSuccess(() -> Component.translatableWithFallback(
                    "message.flexurloot.config.preset_unlimited",
                    "Applied Flex ur Loot unlimited preset (all limits disabled, radius=50)."
            ).withStyle(ChatFormatting.GREEN), true);
        }
        return 1;
    }

    private static boolean ensureServerConfigLoaded(CommandSourceStack source) {
        if (!FlexUrLootServerConfig.SPEC.isLoaded()) {
            source.sendFailure(Component.translatableWithFallback(
                    "message.flexurloot.config.not_loaded",
                    "Flex ur Loot server config is not loaded yet."
            ));
            return false;
        }
        return true;
    }

    private static void sendConfigLine(CommandSourceStack source, String key, String value, ChatFormatting valueColor) {
        source.sendSuccess(() -> Component.literal("  • ")
                .withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(key).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(" = ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(value).withStyle(valueColor)), false);
    }

    private static Component formatGetMessage(String key, String value, ChatFormatting valueColor) {
        return Component.translatableWithFallback(
                "message.flexurloot.config.get",
                "Flex ur Loot config %s = %s",
                Component.literal(key).withStyle(ChatFormatting.YELLOW),
                Component.literal(value).withStyle(valueColor)
        );
    }

    private static Component formatSetMessage(String key, String value, ChatFormatting valueColor) {
        return Component.translatableWithFallback(
                "message.flexurloot.config.set",
                "Updated Flex ur Loot config %s = %s (saved).",
                Component.literal(key).withStyle(ChatFormatting.YELLOW),
                Component.literal(value).withStyle(valueColor)
        ).withStyle(ChatFormatting.GREEN);
    }

    private static CompletableFuture<Suggestions> suggestEffects(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggest(
                Arrays.stream(FlexEffect.values()).map(FlexEffect::id),
                builder
        );
    }

    private static int executeFlex(CommandContext<CommandSourceStack> context, FlexEffect effect) throws CommandSyntaxException {
        return executeFlex(context, effect, -1);
    }

    private static int executeFlex(CommandContext<CommandSourceStack> context, FlexEffect effect, int forcedVariant) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return FlexUrLootService.tryFlexHeldItem(player, effect, forcedVariant) ? 1 : 0;
    }

    private static int executeGuide(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (player.connection.hasChannel(OpenGuidePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, OpenGuidePayload.INSTANCE);
            return 1;
        }

        // Clean fallback for vanilla clients without the mod installed
        player.sendSystemMessage(Component.translatableWithFallback(
                "gui.flexurloot.guide.title",
                "Flex ur Loot — Effects Guide"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("  • 0–19: Normal | 20–39: Emerald | 40–61: Golden | 62–84: Flame | 85–109: Electric | 110+: Cosmic")
                .withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
