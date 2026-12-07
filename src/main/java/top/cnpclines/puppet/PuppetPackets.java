package top.cnpclines.puppet;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.CustomEntities;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.network.NetworkHandler;

public final class PuppetPackets {
    public static final int READ=0,SAVE=1,PLAY=2,PAUSE=3,STOP=4;
    /** data 只是 PuppetNbt 生成的自有片段协议，不允许上传整个 NPC NBT 或磁盘引用。 */
    public record Edit(int entity,int operation,int revision,CompoundTag data) {
        public static void encode(Edit p,FriendlyByteBuf b) {
            b.writeInt(p.entity);b.writeByte(p.operation);b.writeInt(p.revision);b.writeNbt(p.data);
        }
        public static Edit decode(FriendlyByteBuf b) { return new Edit(b.readInt(),b.readUnsignedByte(),b.readInt(),b.readNbt()); }
        public static void handle(Edit p,Supplier<NetworkEvent.Context> context) {
            ServerPlayer player=context.get().getSender();
            if(player!=null && player.level().getEntity(p.entity) instanceof EntityCustomNpc npc) {
                PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();
                String error="";
                if(player.getMainHandItem().getItem()!=CustomItems.wand || player.distanceToSqr(npc)>4096
                    || !CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.NPC_ADVANCED)) error="denied";
                else if(!supported(npc)) error="model";
                else if(p.operation!=READ&&state.storageUnavailable) error="storage";
                else if(p.operation!=READ && p.revision!=state.revision) error="conflict";
                else if(p.operation==SAVE) {
                    try {
                        PuppetState next=PuppetNbt.read(p.data); next.revision=state.revision+1;
                        if((!next.clip.events().equals(state.clip.events())||!scriptBindings(next).equals(scriptBindings(state)))&&!CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.TOOL_SCRIPTER))error="denied";
                        else {((PuppetState.Access)npc).cnpclines$puppet(next);state=next;}
                    } catch(IllegalArgumentException ex) { error="invalid"; }
                } else if(p.operation==PLAY) {
                    if(!state.enabled) error="disabled";
                    else {
                        long now=npc.level().getGameTime();var behavior=state.behaviors;
                        if(behavior.suspended&&(!behavior.base.stopped||behavior.overlay!=null)) {if(!behavior.base.stopped)behavior.base.play(now);}
                        else {behavior.manual=true;behavior.overlay=null;}
                        behavior.suspended=false;if(state.player.time>=behavior.active(state).duration())state.player.time=0;state.player.play(now);
                    }
                } else if(p.operation==PAUSE) {PuppetRuntime.tick(npc,state,npc.level().getGameTime());state.player.playing=false;state.behaviors.base.playing=false;state.behaviors.suspended=true;}
                else if(p.operation==STOP) {state.player.stop();state.behaviors.base.stop();state.behaviors.suspended=true;state.behaviors.overlay=null;state.behaviors.manual=false;}
                else if(p.operation!=READ) error="invalid";
                CompoundTag snapshot=new CompoundTag();
                // 拒绝请求不暴露数据；合法回复仅同步 Lines 根与瞬时播放状态。
                if(!error.equals("denied")) PuppetNbt.writeSpawn(state,snapshot);
                Snapshot reply=new Snapshot(npc.getId(),snapshot,error,p.operation==SAVE&&error.isEmpty());
                NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(()->player),reply);
                if(error.isEmpty()&&p.operation!=READ)
                    NetworkHandler.INSTANCE.send(PacketDistributor.TRACKING_ENTITY.with(()->npc),
                        new Snapshot(npc.getId(),snapshot,"",false));
            }
            context.get().setPacketHandled(true);
        }
    }
    /** 与原生生成包复用同一内联协议，不携带前置的外置引用或其他 NPC 数据。 */
    public record Snapshot(int entity,CompoundTag data,String error,boolean saved) {
        public static void encode(Snapshot p,FriendlyByteBuf b) { b.writeInt(p.entity);b.writeNbt(p.data);b.writeUtf(p.error);b.writeBoolean(p.saved); }
        public static Snapshot decode(FriendlyByteBuf b) { return new Snapshot(b.readInt(),b.readNbt(),b.readUtf(80),b.readBoolean()); }
        public static void handle(Snapshot p,Supplier<NetworkEvent.Context> context) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->top.cnpclines.puppet.client.PuppetClient.receive(p));
            context.get().setPacketHandled(true);
        }
    }
    public static boolean supported(EntityCustomNpc npc) {
        return (npc.getType()==CustomEntities.entityCustomNpc||npc.getType()==CustomEntities.entityNpcAlex)
            && !npc.modelData.hasEntity();
    }
    private static java.util.Map<PuppetBehaviors.Slot,java.util.List<PuppetAnimation.ScriptEvent>> scriptBindings(PuppetState state) {
        var events=new java.util.EnumMap<PuppetBehaviors.Slot,java.util.List<PuppetAnimation.ScriptEvent>>(PuppetBehaviors.Slot.class);
        state.behaviors.bindings.forEach((slot,binding)->{if(!binding.clip().events().isEmpty())events.put(slot,binding.clip().events());});return events;
    }
    public static void broadcast(noppes.npcs.entity.EntityNPCInterface npc,PuppetState state) {
        CompoundTag snapshot=new CompoundTag();PuppetNbt.writeSpawn(state,snapshot);
        NetworkHandler.INSTANCE.send(PacketDistributor.TRACKING_ENTITY.with(()->npc),new Snapshot(npc.getId(),snapshot,"",false));
    }
    public static void register() {
        NetworkHandler.INSTANCE.messageBuilder(Edit.class,7,NetworkDirection.PLAY_TO_SERVER)
            .encoder(Edit::encode).decoder(Edit::decode).consumerMainThread(Edit::handle).add();
        NetworkHandler.INSTANCE.messageBuilder(Snapshot.class,8,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Snapshot::encode).decoder(Snapshot::decode).consumerMainThread(Snapshot::handle).add();
    }
    private PuppetPackets() {}
}
