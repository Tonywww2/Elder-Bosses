package com.tonywww.elder_bosses.platforms.network;

import com.tonywww.elder_bosses.network.ArenaExitWarningPacket;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.network.MaleniaHitFeedbackPacket;
import com.tonywww.elder_bosses.network.BossCombatSnapshotPacket;
import com.tonywww.elder_bosses.network.BossDefeatedPacket;
import com.tonywww.elder_bosses.network.EquipmentSettingsPacket;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.network.MaleniaCombatSnapshotPacket;
import com.tonywww.elder_bosses.network.PlayerRotSnapshotPacket;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
//?} else {
/*import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
*///?}

public final class PlatformNetwork {
        private static final String PROTOCOL_VERSION = "14";
        private static Consumer<BossDefeatedPacket> defeatClientHandler = packet -> {
        };
        private static Consumer<MaleniaCombatSnapshotPacket> combatClientHandler = packet -> {
        };
        private static Consumer<BossCombatSnapshotPacket> bossCombatClientHandler = packet -> {
        };
        private static Consumer<PlayerRotSnapshotPacket> rotClientHandler = packet -> {
        };
        private static Consumer<IndicatorSnapshotPacket> indicatorClientHandler = packet -> {
        };

    private static Consumer<MaleniaHitFeedbackPacket> hitFeedbackHandler = packet -> {};
    private static Consumer<PutrescenceEffectPacket> putrescenceHandler = packet -> {};
    private static Consumer<ArenaExitWarningPacket> arenaExitWarningHandler = packet -> {};

    //? if forge {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            PlatformResourceLocation.id("main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );
    //?}

    private PlatformNetwork() {
    }

    public static void register(IEventBus modBus) {
        Objects.requireNonNull(modBus, "modBus");
        //? if forge {
        int messageId = 0;
        CHANNEL.messageBuilder(
                        MaleniaCombatSnapshotPacket.class,
                        messageId++,
                        NetworkDirection.PLAY_TO_CLIENT
                )
                .encoder(MaleniaCombatSnapshotPacket::write)
                .decoder(MaleniaCombatSnapshotPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    handleOnClient(packet);
                    contextSupplier.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(
                        PlayerRotSnapshotPacket.class,
                        messageId++,
                        NetworkDirection.PLAY_TO_CLIENT
                )
                .encoder(PlayerRotSnapshotPacket::write)
                .decoder(PlayerRotSnapshotPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    handleOnClient(packet);
                    contextSupplier.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(
                        IndicatorSnapshotPacket.class,
                        messageId++,
                        NetworkDirection.PLAY_TO_CLIENT
                )
                .encoder(IndicatorSnapshotPacket::write)
                .decoder(IndicatorSnapshotPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    handleOnClient(packet);
                    contextSupplier.get().setPacketHandled(true);
                })
                .add();
                CHANNEL.messageBuilder(
                                                BossCombatSnapshotPacket.class,
                                                messageId++,
                                                NetworkDirection.PLAY_TO_CLIENT
                                )
                                .encoder(BossCombatSnapshotPacket::write)
                                .decoder(BossCombatSnapshotPacket::read)
                                .consumerMainThread((packet, contextSupplier) -> {
                                        handleOnClient(packet);
                                        contextSupplier.get().setPacketHandled(true);
                                })
                                .add();
        CHANNEL.messageBuilder(BossDefeatedPacket.class, messageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossDefeatedPacket::write)
                .decoder(BossDefeatedPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    handleOnClient(packet);
                    contextSupplier.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(EquipmentSettingsPacket.class, messageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EquipmentSettingsPacket::write)
                .decoder(EquipmentSettingsPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    PlatformEquipmentConfig.receive(packet.settings());
                    contextSupplier.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(MaleniaHitFeedbackPacket.class, messageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MaleniaHitFeedbackPacket::write).decoder(MaleniaHitFeedbackPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    hitFeedbackHandler.accept(packet);
                    contextSupplier.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(PutrescenceEffectPacket.class, messageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PutrescenceEffectPacket::write).decoder(PutrescenceEffectPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    putrescenceHandler.accept(packet);
                    contextSupplier.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(ArenaExitWarningPacket.class, messageId, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ArenaExitWarningPacket::write).decoder(ArenaExitWarningPacket::read)
                .consumerMainThread((packet, contextSupplier) -> {
                    arenaExitWarningHandler.accept(packet);
                    contextSupplier.get().setPacketHandled(true);
                }).add();
        //?} else {
        /*modBus.addListener(PlatformNetwork::registerPayloadHandlers);
        *///?}
    }

    public static void sendTo(ServerPlayer player, MaleniaHitFeedbackPacket packet) {
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new MaleniaHitFeedbackPayload(packet));
        *///?}
    }
    public static void sendTo(ServerPlayer player, PutrescenceEffectPacket packet) {
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new PutrescenceEffectPayload(packet));
        *///?}
    }

    public static void sendTo(ServerPlayer player, ArenaExitWarningPacket packet) {
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new ArenaExitWarningPayload(packet));
        *///?}
    }

    public static void sendTo(ServerPlayer player, EquipmentSettingsPacket packet) {
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new EquipmentSettingsPayload(packet));
        *///?}
    }

    public static void sendTo(ServerPlayer player, BossDefeatedPacket packet) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packet, "packet");
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new BossDefeatedPayload(packet));
        *///?}
    }

    public static void sendTo(ServerPlayer player, MaleniaCombatSnapshotPacket packet) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packet, "packet");
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new MaleniaCombatPayload(packet));
        *///?}
    }

        public static void sendTo(ServerPlayer player, BossCombatSnapshotPacket packet) {
                Objects.requireNonNull(player, "player");
                Objects.requireNonNull(packet, "packet");
                //? if forge {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
                //?} else {
                /*PacketDistributor.sendToPlayer(player, new BossCombatPayload(packet));
                *///?}
        }

    public static void sendTo(ServerPlayer player, PlayerRotSnapshotPacket packet) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packet, "packet");
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new PlayerRotPayload(packet));
        *///?}
    }

    public static void sendTo(ServerPlayer player, IndicatorSnapshotPacket packet) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(packet, "packet");
        //? if forge {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        //?} else {
        /*PacketDistributor.sendToPlayer(player, new IndicatorPayload(packet));
        *///?}
    }

        public static synchronized void installClientHandlers(
                        Consumer<MaleniaCombatSnapshotPacket> combatHandler,
                        Consumer<BossCombatSnapshotPacket> bossCombatHandler,
                        Consumer<PlayerRotSnapshotPacket> rotHandler,
                        Consumer<IndicatorSnapshotPacket> indicatorHandler,
                        Consumer<BossDefeatedPacket> defeatHandler,
                        Consumer<MaleniaHitFeedbackPacket> contactHandler,
                        Consumer<PutrescenceEffectPacket> putrescence,
                        Consumer<ArenaExitWarningPacket> arenaExitWarning
        ) {
                combatClientHandler = Objects.requireNonNull(combatHandler, "combatHandler");
                bossCombatClientHandler = Objects.requireNonNull(
                        bossCombatHandler,
                        "bossCombatHandler"
                );
                rotClientHandler = Objects.requireNonNull(rotHandler, "rotHandler");
                indicatorClientHandler = Objects.requireNonNull(indicatorHandler, "indicatorHandler");
                defeatClientHandler = Objects.requireNonNull(defeatHandler, "defeatHandler");
                hitFeedbackHandler = Objects.requireNonNull(contactHandler, "contactHandler");
                putrescenceHandler = Objects.requireNonNull(putrescence, "putrescence");
                arenaExitWarningHandler = Objects.requireNonNull(arenaExitWarning, "arenaExitWarning");
        }

        private static void handleOnClient(MaleniaCombatSnapshotPacket packet) {
                combatClientHandler.accept(packet);
    }

        private static void handleOnClient(BossCombatSnapshotPacket packet) {
                bossCombatClientHandler.accept(packet);
        }

    private static void handleOnClient(PlayerRotSnapshotPacket packet) {
                rotClientHandler.accept(packet);
    }

    private static void handleOnClient(BossDefeatedPacket packet) {
        defeatClientHandler.accept(packet);
    }

    private static void handleOnClient(IndicatorSnapshotPacket packet) {
                indicatorClientHandler.accept(packet);
    }

    //? if neoforge {
    /*private static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(ArenaExitWarningPayload.TYPE, ArenaExitWarningPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> arenaExitWarningHandler.accept(payload.packet())));
        registrar.playToClient(PutrescenceEffectPayload.TYPE, PutrescenceEffectPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> putrescenceHandler.accept(payload.packet())));
        registrar.playToClient(MaleniaHitFeedbackPayload.TYPE, MaleniaHitFeedbackPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> hitFeedbackHandler.accept(payload.packet())));
        registrar.playToClient(
                EquipmentSettingsPayload.TYPE,
                EquipmentSettingsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> PlatformEquipmentConfig.receive(payload.packet().settings()))
        );
        registrar.playToClient(
                BossDefeatedPayload.TYPE,
                BossDefeatedPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handleOnClient(payload.packet()))
        );
        registrar.playToClient(
                MaleniaCombatPayload.TYPE,
                MaleniaCombatPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> handleOnClient(payload.packet())
                )
        );
        registrar.playToClient(
                BossCombatPayload.TYPE,
                BossCombatPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> handleOnClient(payload.packet())
                )
        );
        registrar.playToClient(
                PlayerRotPayload.TYPE,
                PlayerRotPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> handleOnClient(payload.packet())
                )
        );
        registrar.playToClient(
                IndicatorPayload.TYPE,
                IndicatorPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> handleOnClient(payload.packet())
                )
        );
    }

    private record MaleniaHitFeedbackPayload(MaleniaHitFeedbackPacket packet) implements CustomPacketPayload {
        private static final Type<MaleniaHitFeedbackPayload> TYPE = new Type<>(PlatformResourceLocation.id("malenia_hit_feedback"));
        private static final StreamCodec<RegistryFriendlyByteBuf, MaleniaHitFeedbackPayload> STREAM_CODEC =
                StreamCodec.of((buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new MaleniaHitFeedbackPayload(MaleniaHitFeedbackPacket.read(buffer)));
        @Override public Type<MaleniaHitFeedbackPayload> type() { return TYPE; }
    }
    private record PutrescenceEffectPayload(PutrescenceEffectPacket packet) implements CustomPacketPayload {
        private static final Type<PutrescenceEffectPayload> TYPE = new Type<>(PlatformResourceLocation.id("putrescence_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, PutrescenceEffectPayload> STREAM_CODEC =
                StreamCodec.of((buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new PutrescenceEffectPayload(PutrescenceEffectPacket.read(buffer)));
        @Override public Type<PutrescenceEffectPayload> type() { return TYPE; }
    }

    private record ArenaExitWarningPayload(ArenaExitWarningPacket packet) implements CustomPacketPayload {
        private static final Type<ArenaExitWarningPayload> TYPE = new Type<>(PlatformResourceLocation.id("arena_exit_warning"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ArenaExitWarningPayload> STREAM_CODEC =
                StreamCodec.of((buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new ArenaExitWarningPayload(ArenaExitWarningPacket.read(buffer)));
        @Override public Type<ArenaExitWarningPayload> type() { return TYPE; }
    }

    private record EquipmentSettingsPayload(EquipmentSettingsPacket packet) implements CustomPacketPayload {
        private static final Type<EquipmentSettingsPayload> TYPE = new Type<>(
                PlatformResourceLocation.id("equipment_settings"));
        private static final StreamCodec<RegistryFriendlyByteBuf, EquipmentSettingsPayload> STREAM_CODEC =
                StreamCodec.of((buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new EquipmentSettingsPayload(EquipmentSettingsPacket.read(buffer)));

        @Override
        public Type<EquipmentSettingsPayload> type() {
            return TYPE;
        }
    }

    private record BossDefeatedPayload(BossDefeatedPacket packet) implements CustomPacketPayload {
        private static final Type<BossDefeatedPayload> TYPE = new Type<>(
                PlatformResourceLocation.id("boss_defeated"));
        private static final StreamCodec<RegistryFriendlyByteBuf, BossDefeatedPayload> STREAM_CODEC =
                StreamCodec.of((buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new BossDefeatedPayload(BossDefeatedPacket.read(buffer)));

        private BossDefeatedPayload {
            Objects.requireNonNull(packet, "packet");
        }

        @Override
        public Type<BossDefeatedPayload> type() {
            return TYPE;
        }
    }

    private record MaleniaCombatPayload(MaleniaCombatSnapshotPacket packet)
            implements CustomPacketPayload {
        private static final Type<MaleniaCombatPayload> TYPE = new Type<>(
                PlatformResourceLocation.id("malenia_combat_snapshot")
        );
        private static final StreamCodec<RegistryFriendlyByteBuf, MaleniaCombatPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new MaleniaCombatPayload(MaleniaCombatSnapshotPacket.read(buffer))
                );

        private MaleniaCombatPayload {
            Objects.requireNonNull(packet, "packet");
        }

        @Override
        public Type<MaleniaCombatPayload> type() {
            return TYPE;
        }
    }

    private record PlayerRotPayload(PlayerRotSnapshotPacket packet)
            implements CustomPacketPayload {
        private static final Type<PlayerRotPayload> TYPE = new Type<>(
                PlatformResourceLocation.id("player_rot_snapshot")
        );
        private static final StreamCodec<RegistryFriendlyByteBuf, PlayerRotPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new PlayerRotPayload(PlayerRotSnapshotPacket.read(buffer))
                );

        private PlayerRotPayload {
            Objects.requireNonNull(packet, "packet");
        }

        @Override
        public Type<PlayerRotPayload> type() {
            return TYPE;
        }
    }

        private record BossCombatPayload(BossCombatSnapshotPacket packet)
                        implements CustomPacketPayload {
                private static final Type<BossCombatPayload> TYPE = new Type<>(
                                PlatformResourceLocation.id("boss_combat_snapshot")
                );
                private static final StreamCodec<RegistryFriendlyByteBuf, BossCombatPayload> STREAM_CODEC =
                                StreamCodec.of(
                                                (buffer, payload) -> payload.packet().write(buffer),
                                                buffer -> new BossCombatPayload(BossCombatSnapshotPacket.read(buffer))
                                );

                private BossCombatPayload {
                        Objects.requireNonNull(packet, "packet");
                }

                @Override
                public Type<BossCombatPayload> type() {
                        return TYPE;
                }
        }

    private record IndicatorPayload(IndicatorSnapshotPacket packet)
            implements CustomPacketPayload {
        private static final Type<IndicatorPayload> TYPE = new Type<>(
                PlatformResourceLocation.id("indicator_snapshot")
        );
        private static final StreamCodec<RegistryFriendlyByteBuf, IndicatorPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buffer, payload) -> payload.packet().write(buffer),
                        buffer -> new IndicatorPayload(IndicatorSnapshotPacket.read(buffer))
                );

        private IndicatorPayload {
            Objects.requireNonNull(packet, "packet");
        }

        @Override
        public Type<IndicatorPayload> type() {
            return TYPE;
        }
    }
    *///?}
}
