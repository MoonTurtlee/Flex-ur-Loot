package com.itemflex.command;

import com.itemflex.config.ItemFlexServerConfig;
import com.itemflex.flex.FlexEffect;
import com.itemflex.flex.ItemFlexService;
import com.itemflex.network.FlexShowcasePayload;
import com.itemflex.network.OpenGuidePayload;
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
        dispatcher.register(buildFlexCommand("flex", false));
        dispatcher.register(buildFlexCommand("itemflex", true));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildFlexCommand(String literal, boolean includeConfig) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(literal)
                .executes(ctx -> executeFlex(ctx, FlexEffect.AUTO))
                .then(Commands.literal("guide").executes(ModCommands::executeGuide));

        if (includeConfig) {
            root.then(buildConfigCommand());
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
                ItemFlexServerConfig::getCooldownSeconds,
                v -> {
                    ItemFlexServerConfig.COOLDOWN_SECONDS.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowMultiItemFlex",
                ItemFlexServerConfig::isMultiItemFlexAllowed,
                v -> {
                    ItemFlexServerConfig.ALLOW_MULTI_ITEM_FLEX.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "maxItemsPerMessage", 0, Integer.MAX_VALUE,
                ItemFlexServerConfig::getMaxItemsPerMessage,
                v -> {
                    ItemFlexServerConfig.MAX_ITEMS_PER_MESSAGE.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "enableChatPlaceholder",
                ItemFlexServerConfig::isChatPlaceholderEnabled,
                v -> {
                    ItemFlexServerConfig.ENABLE_CHAT_PLACEHOLDER.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "maxPlaceholdersPerMessage", 0, Integer.MAX_VALUE,
                ItemFlexServerConfig::getMaxPlaceholdersPerMessage,
                v -> {
                    ItemFlexServerConfig.MAX_PLACEHOLDERS_PER_MESSAGE.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowFlexEffects",
                ItemFlexServerConfig::isFlexEffectsAllowed,
                v -> {
                    ItemFlexServerConfig.ALLOW_FLEX_EFFECTS.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerBoolOption(
                getNode, setNode, "allowFlexShowcase",
                ItemFlexServerConfig::isFlexShowcaseAllowed,
                v -> {
                    ItemFlexServerConfig.ALLOW_FLEX_SHOWCASE.set(v);
                    ItemFlexServerConfig.save();
                }
        );
        registerIntOption(
                getNode, setNode, "showcaseRadiusBlocks", 1, 1000,
                ItemFlexServerConfig::getShowcaseRadiusBlocks,
                v -> {
                    ItemFlexServerConfig.SHOWCASE_RADIUS_BLOCKS.set(v);
                    ItemFlexServerConfig.save();
                }
        );

        LiteralArgumentBuilder<CommandSourceStack> presetNode = Commands.literal("preset")
                .then(Commands.literal("unlimited").executes(ctx -> applyPreset(ctx, false)))
                .then(Commands.literal("public").executes(ctx -> applyPreset(ctx, true)));

        return Commands.literal("config")
                .requires(source -> source.hasPermission(OP_PERMISSION_LEVEL))
                .executes(ModCommands::executeConfigList)
                .then(Commands.literal("list").executes(ModCommands::executeConfigList))
                .then(getNode)
                .then(setNode)
                .then(presetNode)
                .then(Commands.literal("reset").executes(ctx -> applyPreset(ctx, false)));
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
                "message.itemflex.config.list_header",
                "ItemFlex Server Config:"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

        source.sendSuccess(() -> header, false);
        sendConfigLine(source, "cooldownSeconds", String.valueOf(ItemFlexServerConfig.getCooldownSeconds()), ChatFormatting.AQUA);
        sendConfigLine(source, "allowMultiItemFlex", String.valueOf(ItemFlexServerConfig.isMultiItemFlexAllowed()),
                ItemFlexServerConfig.isMultiItemFlexAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "maxItemsPerMessage", String.valueOf(ItemFlexServerConfig.getMaxItemsPerMessage()), ChatFormatting.AQUA);
        sendConfigLine(source, "enableChatPlaceholder", String.valueOf(ItemFlexServerConfig.isChatPlaceholderEnabled()),
                ItemFlexServerConfig.isChatPlaceholderEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "maxPlaceholdersPerMessage", String.valueOf(ItemFlexServerConfig.getMaxPlaceholdersPerMessage()), ChatFormatting.AQUA);
        sendConfigLine(source, "allowFlexEffects", String.valueOf(ItemFlexServerConfig.isFlexEffectsAllowed()),
                ItemFlexServerConfig.isFlexEffectsAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "allowFlexShowcase", String.valueOf(ItemFlexServerConfig.isFlexShowcaseAllowed()),
                ItemFlexServerConfig.isFlexShowcaseAllowed() ? ChatFormatting.GREEN : ChatFormatting.RED);
        sendConfigLine(source, "showcaseRadiusBlocks", String.valueOf(ItemFlexServerConfig.getShowcaseRadiusBlocks()), ChatFormatting.AQUA);
        return 1;
    }

    private static int applyPreset(CommandContext<CommandSourceStack> ctx, boolean publicPreset) {
        CommandSourceStack source = ctx.getSource();
        if (!ensureServerConfigLoaded(source)) {
            return 0;
        }

        if (publicPreset) {
            ItemFlexServerConfig.applyPublicPreset();
            source.sendSuccess(() -> Component.translatableWithFallback(
                    "message.itemflex.config.preset_public",
                    "Applied ItemFlex public server preset (cooldown=2s, maxItems=6, maxPlaceholders=3, radius=50)."
            ).withStyle(ChatFormatting.GREEN), true);
        } else {
            ItemFlexServerConfig.applyUnlimitedPreset();
            source.sendSuccess(() -> Component.translatableWithFallback(
                    "message.itemflex.config.preset_unlimited",
                    "Applied ItemFlex unlimited default preset (all limits disabled, radius=50)."
            ).withStyle(ChatFormatting.GREEN), true);
        }
        return 1;
    }

    private static boolean ensureServerConfigLoaded(CommandSourceStack source) {
        if (!ItemFlexServerConfig.SPEC.isLoaded()) {
            source.sendFailure(Component.translatableWithFallback(
                    "message.itemflex.config.not_loaded",
                    "ItemFlex server config is not loaded yet."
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
                "message.itemflex.config.get",
                "ItemFlex config %s = %s",
                Component.literal(key).withStyle(ChatFormatting.YELLOW),
                Component.literal(value).withStyle(valueColor)
        );
    }

    private static Component formatSetMessage(String key, String value, ChatFormatting valueColor) {
        return Component.translatableWithFallback(
                "message.itemflex.config.set",
                "Updated ItemFlex config %s = %s (saved).",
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
        return ItemFlexService.tryFlexHeldItem(player, effect, forcedVariant) ? 1 : 0;
    }

    private static int executeGuide(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (player.connection.hasChannel(OpenGuidePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, OpenGuidePayload.INSTANCE);
            return 1;
        }

        // Clean fallback for vanilla clients without the mod installed
        player.sendSystemMessage(Component.translatableWithFallback(
                "gui.itemflex.guide.title",
                "ItemFlex — Effects Guide"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("  • 0–19: Normal | 20–39: Emerald | 40–61: Golden | 62–84: Flame | 85–109: Electric | 110+: Cosmic")
                .withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
