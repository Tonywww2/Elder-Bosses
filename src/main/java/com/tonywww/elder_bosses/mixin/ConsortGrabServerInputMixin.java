package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ConsortGrabServerInputMixin {
    @Shadow public ServerPlayer player;
    @SuppressWarnings("unchecked")
    @Inject(method={"handleMovePlayer","handlePlayerAction","handlePlayerCommand","handleSetCarriedItem",
            "handleContainerClick","handleContainerButtonClick","handleUseItem","handleUseItemOn","handleInteract","handlePlayerAbilities"},
            at=@At("HEAD"),cancellable=true)
    private void elderBosses$grabAction(@Coerce Packet<?> packet,CallbackInfo ci) {
        // Packet callbacks also arrive on Netty. Transfer before reading the server-only hold map.
        PacketUtils.ensureRunningOnSameThread((Packet<ServerGamePacketListener>)packet,
                (ServerGamePacketListenerImpl)(Object)this,player.serverLevel());
        if(!PromisedConsortSourceGrab.held(player) && !com.tonywww.elder_bosses.boss.malenia.server.MaleniaIntentExecutor.held(player)) return;
        if(packet instanceof ServerboundContainerClickPacket || packet instanceof ServerboundContainerButtonClickPacket)
            player.containerMenu.sendAllDataToRemote();
        if(packet instanceof ServerboundSetCarriedItemPacket)
            player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
        ci.cancel();
    }
}
