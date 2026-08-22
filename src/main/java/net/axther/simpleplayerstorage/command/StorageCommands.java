package net.axther.simpleplayerstorage.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageTier;
import org.slf4j.Logger;

public final class StorageCommands {
    private static final Logger LOGGER = LogUtils.getLogger();

    private StorageCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("simpleplayerstorage")
                .requires(Commands.hasPermission(permission()))
                .then(Commands.literal("info")
                        .executes(context -> info(context.getSource(), context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> info(
                                        context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("tier")
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> tierGet(
                                                context.getSource(), EntityArgument.getPlayer(context, "player")))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("tier", StringArgumentType.word())
                                                .suggests((context, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(StorageTier.values())
                                                                .map(tier -> tier.name().toLowerCase(Locale.ROOT)),
                                                        builder))
                                                .executes(StorageCommands::tierSet)))))
                .then(Commands.literal("capacity")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> capacity(
                                        context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("clear")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("confirm").executes(StorageCommands::clear))))
                .then(Commands.literal("reload").executes(context -> {
                    ServerConfigManager.load();
                    context.getSource().sendSuccess(
                            () -> Component.translatable("command.simpleplayerstorage.reloaded"), true);
                    return 1;
                })));
    }

    private static PermissionCheck permission() {
        return switch (ServerConfigManager.get().operatorPermissionLevel()) {
            case 0 -> Commands.LEVEL_ALL;
            case 1 -> Commands.LEVEL_MODERATORS;
            case 2 -> Commands.LEVEL_GAMEMASTERS;
            case 3 -> Commands.LEVEL_ADMINS;
            default -> Commands.LEVEL_OWNERS;
        };
    }

    private static int info(CommandSourceStack source, ServerPlayer player) {
        PlayerStorageData data = database(source).getOrCreate(player.getUUID());
        StorageCapacity capacity = ServerConfigManager.get().capacity(data.tier());
        source.sendSuccess(
                () -> Component.translatable(
                        "command.simpleplayerstorage.info",
                        player.getDisplayName(),
                        tierName(data.tier()),
                        data.occupiedVariants(),
                        capacity.variants(),
                        data.totalItems(),
                        capacity.items()),
                false);
        return 1;
    }

    private static int tierGet(CommandSourceStack source, ServerPlayer player) {
        StorageTier tier = database(source).getOrCreate(player.getUUID()).tier();
        source.sendSuccess(
                () -> Component.translatable(
                        "command.simpleplayerstorage.tier_get", player.getDisplayName(), tierName(tier)),
                false);
        return 1;
    }

    private static int tierSet(CommandContext<CommandSourceStack> context) {
        ServerPlayer player;
        try {
            player = EntityArgument.getPlayer(context, "player");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
        String name = StringArgumentType.getString(context, "tier");
        StorageTier tier = StorageTier.byName(name).orElse(null);
        if (tier == null) {
            context.getSource().sendFailure(Component.translatable("command.simpleplayerstorage.unknown_tier", name));
            return 0;
        }
        PlayerStorageDatabase database = database(context.getSource());
        database.mutate(player.getUUID(), data -> data.setTierByAdministrator(tier));
        PlayerStorageData data = database.getOrCreate(player.getUUID());
        boolean over = data.isOverCapacity(ServerConfigManager.get().capacity(tier));
        context.getSource().sendSuccess(
                () -> Component.translatable(
                        "command.simpleplayerstorage.tier_set", player.getDisplayName(), tierName(tier)),
                true);
        if (over) {
            context.getSource().sendFailure(Component.translatable("command.simpleplayerstorage.tier_set_over_capacity"));
        }
        return 1;
    }

    private static int capacity(CommandSourceStack source, ServerPlayer player) {
        PlayerStorageData data = database(source).getOrCreate(player.getUUID());
        StorageCapacity capacity = ServerConfigManager.get().capacity(data.tier());
        source.sendSuccess(
                () -> Component.translatable(
                        "command.simpleplayerstorage.capacity",
                        player.getDisplayName(),
                        data.occupiedVariants(),
                        capacity.variants(),
                        data.totalItems(),
                        capacity.items(),
                        data.isOverCapacity(capacity)),
                false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) {
        ServerPlayer player;
        try {
            player = EntityArgument.getPlayer(context, "player");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
        PlayerStorageDatabase database = database(context.getSource());
        PlayerStorageData data = database.getOrCreate(player.getUUID());
        int entries = data.occupiedVariants();
        long items = data.totalItems();
        database.clear(player.getUUID());
        context.getSource().sendSuccess(
                () -> Component.translatable(
                        "command.simpleplayerstorage.cleared", entries, items, player.getDisplayName()),
                true);
        LOGGER.warn(
                "SimplePlayerStorage clear: operator={} target={} uuid={} entries={} items={}",
                context.getSource().getTextName(),
                player.getScoreboardName(),
                player.getUUID(),
                entries,
                items);
        return 1;
    }

    private static PlayerStorageDatabase database(CommandSourceStack source) {
        return PlayerStorageDatabase.get(source.getServer());
    }

    private static Component tierName(StorageTier tier) {
        return Component.translatable("tier.simpleplayerstorage." + tier.name().toLowerCase(Locale.ROOT));
    }
}
