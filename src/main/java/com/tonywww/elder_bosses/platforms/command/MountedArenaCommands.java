package com.tonywww.elder_bosses.platforms.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.arena.MountedArenaPlacement;
import com.tonywww.elder_bosses.platforms.arena.MountedArenaSummoning;
import java.io.IOException;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

final class MountedArenaCommands {
    private static final String PREFIX = "commands.elder_bosses.mounted.";
    private record ReturnPoint(ResourceKey<Level> dimension, Vec3 feet, float yaw, float pitch) {}
    private static final Map<ServerPlayer, ReturnPoint> RETURNS = new WeakHashMap<>();

    private MountedArenaCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> branch(boolean fissure) {
        var root = Commands.literal(fissure ? "fissure" : "mounted").requires(source -> source.hasPermission(2));
        var build = Commands.argument("center", BlockPosArgument.blockPos())
                .executes(c -> execute(fissure, c.getSource(), BlockPosArgument.getBlockPos(c, "center"), "build", Rotation.NONE));
        String[] names = {"north", "east", "south", "west"};
        for (int i = 0; i < names.length; i++) {
            Rotation rotation = Rotation.values()[i];
            build.then(Commands.literal(names[i]).executes(c -> execute(fissure, c.getSource(),
                    BlockPosArgument.getBlockPos(c, "center"), "build", rotation)));
        }
        root.then(Commands.literal("build").then(build));
        for (String op : new String[]{"info", "enter", "start", "stop", "undo"}) {
            root.then(Commands.literal(op).then(Commands.argument("center", BlockPosArgument.blockPos())
                    .executes(c -> execute(fissure, c.getSource(), BlockPosArgument.getBlockPos(c, "center"), op, Rotation.NONE))));
        }
        return root.then(Commands.literal("return").executes(c -> leave(c.getSource())));
    }

    private static int execute(boolean fissure, CommandSourceStack source, BlockPos origin, String op, Rotation rotation)
            throws CommandSyntaxException {
        var level = source.getLevel();
        String prefix = fissure ? "commands.elder_bosses.fissure." : PREFIX;
        try {
            if (op.equals("build")) {
                MountedArenaPlacement.build(level, new MountedArenaSite(origin, rotation, fissure));
            } else if (op.equals("undo")) {
                MountedArenaPlacement.undo(level, origin, fissure);
            } else {
                var site = MountedArenaPlacement.find(level, origin);
                if (site.fissure() != fissure) throw failure("wrong_site");
                if (op.equals("info")) {
                    source.sendSuccess(() -> Component.translatable(prefix + "info", origin.toShortString(),
                            site.entrance().toShortString(), site.spawn().toShortString(), site.altar().toShortString()), false);
                    return 1;
                }
                // Start requests its own spawn chunks. Enter and stop still require a loaded arena.
                if (!op.equals("start")) MountedArenaPlacement.checkLoaded(level, site);
                switch (op) {
                    case "enter" -> enter(source.getPlayerOrException(), level, site);
                    case "start" -> {
                        Component error = MountedArenaSummoning.start(level, site);
                        if (error != null) throw new SimpleCommandExceptionType(error).create();
                    }
                    case "stop" -> stop(level, site);
                    default -> throw new IllegalArgumentException(op);
                }
            }
            source.sendSuccess(() -> Component.translatable(prefix + op, origin.toShortString()), !op.equals("enter"));
            return 1;
        } catch (IOException | IllegalArgumentException exception) {
            throw new SimpleCommandExceptionType(Component.translatable(
                    "commands.elder_bosses.arena.failed", exception.getMessage())).create();
        }
    }

    private static void stop(ServerLevel level, MountedArenaSite site) throws CommandSyntaxException {
        var riders = level.getEntitiesOfClass(MountedTrialEntity.class, site.volume(), rider -> rider.belongsTo(site));
        if (riders.isEmpty()) throw failure("inactive");
        for (var rider : riders) rider.discard();
    }

    private static void enter(ServerPlayer player, ServerLevel level, MountedArenaSite site) throws CommandSyntaxException {
        if (player.level() != level) throw failure("unavailable");
        var entry = Vec3.atBottomCenterOf(site.entrance());
        var aim = (site.fissure() ? Vec3.atBottomCenterOf(site.altar()) : site.home()).subtract(entry);
        var previous = new ReturnPoint(level.dimension(), player.position(), player.getYRot(), player.getXRot());
        teleport(player, entry, (float) Math.toDegrees(Math.atan2(-aim.x, aim.z)), 0, true);
        // Re-entering from inside the arena must not overwrite the way back.
        var saved = RETURNS.get(player);
        if (saved == null || !saved.dimension().equals(level.dimension()) || !site.volume().contains(previous.feet())) {
            RETURNS.put(player, previous);
        }
    }

    private static int leave(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var saved = RETURNS.get(player);
        if (saved == null || !saved.dimension().equals(player.level().dimension())) throw failure("no_return");
        teleport(player, saved.feet(), saved.yaw(), saved.pitch(), !player.getAbilities().flying);
        RETURNS.remove(player);
        source.sendSuccess(() -> Component.translatable(PREFIX + "return"), false);
        return 1;
    }

    private static void teleport(ServerPlayer player, Vec3 feet, float yaw, float pitch, boolean requireGround)
            throws CommandSyntaxException {
        var level = player.serverLevel();
        var box = player.getBoundingBox().move(feet.subtract(player.position()));
        if (!player.isAlive() || player.isPassenger() || player.isSleeping()
                || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY - 1, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                || !level.getWorldBorder().isWithinBounds(box)
                || !level.noCollision(player, box) || level.containsAnyLiquid(box)
                || requireGround && !level.getBlockCollisions(player, box.move(0, -0.1, 0)).iterator().hasNext()) {
            throw failure("unavailable");
        }
        player.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    private static CommandSyntaxException failure(String key, Object... args) {
        return new SimpleCommandExceptionType(Component.translatable(PREFIX + key, args)).create();
    }
}
