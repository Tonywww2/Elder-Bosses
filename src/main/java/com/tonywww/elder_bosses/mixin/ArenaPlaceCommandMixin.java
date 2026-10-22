package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.platforms.arena.PlatformArenaCommandPlacement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.PlaceCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

/** Vanilla /place writes pieces but omits the structure records needed by altars. */
@Mixin(PlaceCommand.class)
public abstract class ArenaPlaceCommandMixin {
    @Inject(method = "placeStructure", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILHARD)
    private static void elderBosses$registerArena(CommandSourceStack source, Holder.Reference<Structure> holder,
            BlockPos position, CallbackInfoReturnable<Integer> callback, ServerLevel level,
            Structure structure, ChunkGenerator generator, StructureStart start) {
        PlatformArenaCommandPlacement.register(level, start);
    }
}
