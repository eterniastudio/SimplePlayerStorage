package net.axther.simpleplayerstorage.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import java.util.Locale;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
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
import net.axther.simpleplayerstorage.storage.StorageIntegrityReport;
import net.axther.simpleplayerstorage.backup.BackupReason;
import net.axther.simpleplayerstorage.backup.StorageBackupMetadata;
import net.axther.simpleplayerstorage.backup.StorageBackupService;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.storage.LevelResource;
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
                .then(Commands.literal("integrity")
                        .then(Commands.literal("check")
                                .executes(context -> integrityCheck(
                                        context.getSource(), context.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> integrityCheck(
                                                context.getSource(), EntityArgument.getPlayer(context, "player")))))
                        .then(Commands.literal("repair")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.literal("confirm").executes(StorageCommands::integrityRepair)))))
                .then(Commands.literal("backup")
                        .then(Commands.literal("create")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(StorageCommands::backupCreate)))
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(StorageCommands::backupList)))
                        .then(Commands.literal("inspect")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("backup-id", StringArgumentType.word())
                                                .executes(StorageCommands::backupInspect))))
                        .then(Commands.literal("restore")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("backup-id", StringArgumentType.word())
                                                .then(Commands.literal("confirm")
                                                        .executes(StorageCommands::backupRestore))))))
                .then(Commands.literal("export")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(StorageCommands::diagnosticExport)))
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
        if (!createSafetyBackup(context.getSource(), player, data, BackupReason.PRE_CLEAR)) {
            context.getSource().sendFailure(Component.literal("Clear aborted because the safety backup failed."));
            return 0;
        }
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

    private static int integrityCheck(CommandSourceStack source, ServerPlayer player) {
        PlayerStorageData data = database(source).getOrCreate(player.getUUID());
        StorageIntegrityReport report =
                data.integrityReport(ServerConfigManager.get().capacity(data.tier()));
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "%s integrity: version=%d entries=%d cached=%d recalculated=%d duplicates=%d invalid=%d malformed=%d quarantined=%d overCapacity=%s repairRecommended=%s",
                        player.getScoreboardName(),
                        report.dataVersion(),
                        report.entryCount(),
                        report.cachedTotal(),
                        report.recalculatedTotal(),
                        report.duplicateKeys(),
                        report.invalidQuantities(),
                        report.malformedEntries(),
                        report.quarantinedEntries(),
                        report.overCapacity(),
                        report.repairRecommended())),
                false);
        return report.repairRecommended() ? 0 : 1;
    }

    private static int integrityRepair(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        PlayerStorageDatabase database = database(context.getSource());
        PlayerStorageData data = database.getOrCreate(player.getUUID());
        if (!createSafetyBackup(context.getSource(), player, data, BackupReason.INTEGRITY_REPAIR)) {
            context.getSource().sendFailure(Component.literal("Repair aborted because the safety backup failed."));
            return 0;
        }
        StorageIntegrityReport before = data.integrityReport(ServerConfigManager.get().capacity(data.tier()));
        boolean acknowledged = database.mutate(player.getUUID(), PlayerStorageData::acknowledgeSafeIntegrityRepairs);
        StorageIntegrityReport after = data.integrityReport(ServerConfigManager.get().capacity(data.tier()));
        context.getSource().sendSuccess(
                () -> Component.literal("Integrity repair completed: safeRepairs=" + acknowledged
                        + ", quarantinedPreserved=" + after.quarantinedEntries()
                        + ", total=" + after.recalculatedTotal()),
                true);
        LOGGER.warn(
                "SimplePlayerStorage integrity repair: operator={} target={} uuid={} duplicates={} invalid={} quarantinedPreserved={}",
                context.getSource().getTextName(),
                player.getScoreboardName(),
                player.getUUID(),
                before.duplicateKeys(),
                before.invalidQuantities(),
                after.quarantinedEntries());
        return 1;
    }

    private static int backupCreate(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        try {
            StorageBackupMetadata backup = backupService(context.getSource()).create(
                    player.getUUID(),
                    player.getScoreboardName(),
                    database(context.getSource()).getOrCreate(player.getUUID()),
                    BackupReason.MANUAL,
                    Instant.now());
            context.getSource().sendSuccess(
                    () -> Component.literal("Created backup " + backup.backupId() + " (" + backup.totalItems()
                            + " items)."),
                    true);
            return 1;
        } catch (IOException | RuntimeException exception) {
            return backupFailure(context.getSource(), "create", exception);
        }
    }

    private static int backupList(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        try {
            var backups = backupService(context.getSource()).list(player.getUUID());
            context.getSource().sendSuccess(
                    () -> Component.literal("Backups for " + player.getScoreboardName() + ": " + backups.size()), false);
            for (StorageBackupMetadata backup : backups) {
                context.getSource().sendSuccess(
                        () -> Component.literal(backup.backupId() + " " + backup.reason() + " " + backup.totalItems()
                                + " items @ " + backup.createdAt()),
                        false);
            }
            return backups.size();
        } catch (IOException | RuntimeException exception) {
            return backupFailure(context.getSource(), "list", exception);
        }
    }

    private static int backupInspect(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        String backupId = StringArgumentType.getString(context, "backup-id");
        try {
            StorageBackupMetadata backup = backupService(context.getSource()).inspect(player.getUUID(), backupId);
            context.getSource().sendSuccess(
                    () -> Component.literal("Backup " + backup.backupId() + ": player=" + backup.playerId()
                            + " version=" + backup.dataVersion() + " tier=" + backup.tier() + " entries="
                            + backup.entryCount() + " items=" + backup.totalItems() + " reason=" + backup.reason()),
                    false);
            return 1;
        } catch (IOException | RuntimeException exception) {
            return backupFailure(context.getSource(), "inspect", exception);
        }
    }

    private static int backupRestore(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        String backupId = StringArgumentType.getString(context, "backup-id");
        PlayerStorageDatabase database = database(context.getSource());
        PlayerStorageData current = database.getOrCreate(player.getUUID());
        long previousTotal = current.totalItems();
        try {
            StorageBackupService backups = backupService(context.getSource());
            backups.create(
                    player.getUUID(),
                    player.getScoreboardName(),
                    current,
                    BackupReason.PRE_RESTORE,
                    Instant.now());
            PlayerStorageData restored = backups.restore(player.getUUID(), backupId);
            player.closeContainer();
            PlayerStorageData replacement = database.replace(player.getUUID(), restored);
            context.getSource().sendSuccess(
                    () -> Component.literal("Restored backup " + backupId + ": " + previousTotal + " -> "
                            + replacement.totalItems() + " items."),
                    true);
            LOGGER.warn(
                    "SimplePlayerStorage restore: operator={} target={} uuid={} backup={} oldItems={} newItems={}",
                    context.getSource().getTextName(),
                    player.getScoreboardName(),
                    player.getUUID(),
                    backupId,
                    previousTotal,
                    replacement.totalItems());
            return 1;
        } catch (IOException | RuntimeException exception) {
            return backupFailure(context.getSource(), "restore", exception);
        }
    }

    private static int diagnosticExport(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerArgument(context);
        if (player == null) {
            return 0;
        }
        try {
            Path directory = context.getSource()
                    .getServer()
                    .getWorldPath(LevelResource.ROOT)
                    .resolve("simpleplayerstorage")
                    .resolve("exports")
                    .toAbsolutePath()
                    .normalize();
            Files.createDirectories(directory);
            Path export = directory.resolve(player.getUUID() + "-" + Instant.now().toEpochMilli() + ".snbt");
            var ops = context.getSource()
                    .getServer()
                    .registryAccess()
                    .createSerializationContext(NbtOps.INSTANCE);
            String snbt = PlayerStorageData.CODEC
                    .encodeStart(ops, database(context.getSource()).getOrCreate(player.getUUID()))
                    .getOrThrow()
                    .toString();
            Files.writeString(export, snbt, StandardCharsets.UTF_8);
            context.getSource().sendSuccess(
                    () -> Component.literal("Diagnostic-only export written inside the world save: "
                            + export.getFileName()),
                    false);
            return 1;
        } catch (IOException | RuntimeException exception) {
            context.getSource().sendFailure(Component.literal("Diagnostic export failed: " + exception.getMessage()));
            LOGGER.error("SimplePlayerStorage diagnostic export failed", exception);
            return 0;
        }
    }

    private static boolean createSafetyBackup(
            CommandSourceStack source, ServerPlayer player, PlayerStorageData data, BackupReason reason) {
        if (!ServerConfigManager.get().enableBackups()) {
            source.sendFailure(Component.literal("Safety backups are disabled by server configuration."));
            return false;
        }
        try {
            backupService(source).create(
                    player.getUUID(), player.getScoreboardName(), data, reason, Instant.now());
            return true;
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("SimplePlayerStorage safety backup failed for {}", player.getUUID(), exception);
            return false;
        }
    }

    private static StorageBackupService backupService(CommandSourceStack source) {
        return new StorageBackupService(
                source.getServer().getWorldPath(LevelResource.ROOT),
                source.getServer().registryAccess().createSerializationContext(NbtOps.INSTANCE),
                ServerConfigManager.get().backupRetentionCount());
    }

    private static ServerPlayer playerArgument(CommandContext<CommandSourceStack> context) {
        try {
            return EntityArgument.getPlayer(context, "player");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return null;
        }
    }

    private static int backupFailure(CommandSourceStack source, String operation, Exception exception) {
        source.sendFailure(Component.literal("Backup " + operation + " failed: " + exception.getMessage()));
        LOGGER.error("SimplePlayerStorage backup {} failed", operation, exception);
        return 0;
    }

    private static PlayerStorageDatabase database(CommandSourceStack source) {
        return PlayerStorageDatabase.get(source.getServer());
    }

    private static Component tierName(StorageTier tier) {
        return Component.translatable("tier.simpleplayerstorage." + tier.name().toLowerCase(Locale.ROOT));
    }
}
