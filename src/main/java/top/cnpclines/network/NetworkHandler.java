package top.cnpclines.network;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import top.cnpclines.faction.FactionPackets;

public final class NetworkHandler {
    // Installed by the physical client entry point; common classes never reference GUI types.
    public static Consumer<OpenCustomBarOverlayPacket> overlay = packet -> {};
    public static Consumer<CompoundTag> factionSnapshot = data -> {};
    public static Consumer<top.cnpclines.story.StoryPackets.Result> storyResult = packet -> {};
    public static Consumer<top.cnpclines.puppet.PuppetPackets.Snapshot> puppetSnapshot = packet -> {};
    private NetworkHandler() {
    }

    public static void registerMessages(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.3");
        registrar.playToClient(
            OpenCustomBarOverlayPacket.TYPE,
            OpenCustomBarOverlayPacket.STREAM_CODEC,
            OpenCustomBarOverlayPacket::handle
        );
        FactionPackets.register(registrar);
        top.cnpclines.story.StoryPackets.register(registrar);
        top.cnpclines.puppet.PuppetPackets.register(registrar);
    }

    public static void sendToPlayer(ServerPlayer player, OpenCustomBarOverlayPacket packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }
}
