package top.cnpclines.puppet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import noppes.npcs.CustomEntities;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.network.NetworkHandler;

/** Only Lines' validated protocol crosses this boundary, never a full NPC tag or disk reference. */
public final class PuppetPackets {
    public static final int READ=0,SAVE=1,PLAY=2,PAUSE=3,STOP=4;
    public record Edit(int entity,int operation,int revision,CompoundTag data) implements CustomPacketPayload {
        public static final Type<Edit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cnpclines","puppet_edit"));
        public static final StreamCodec<FriendlyByteBuf,Edit> STREAM_CODEC=StreamCodec.of((b,p)->encode(p,b),Edit::decode);
        @Override public Type<Edit> type(){return TYPE;}
        public static void encode(Edit p,FriendlyByteBuf b){b.writeInt(p.entity);b.writeByte(p.operation);b.writeInt(p.revision);b.writeNbt(p.data);}
        public static Edit decode(FriendlyByteBuf b){return new Edit(b.readInt(),b.readUnsignedByte(),b.readInt(),b.readNbt());}
        public static void handle(Edit p,IPayloadContext context) {
            context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)edit(player,p);});
        }
    }
    public record Snapshot(int entity,CompoundTag data,String error,boolean saved) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cnpclines","puppet_snapshot"));
        public static final StreamCodec<FriendlyByteBuf,Snapshot> STREAM_CODEC=StreamCodec.of((b,p)->encode(p,b),Snapshot::decode);
        @Override public Type<Snapshot> type(){return TYPE;}
        public static void encode(Snapshot p,FriendlyByteBuf b){b.writeInt(p.entity);b.writeNbt(p.data);b.writeUtf(p.error,80);b.writeBoolean(p.saved);}
        public static Snapshot decode(FriendlyByteBuf b){return new Snapshot(b.readInt(),b.readNbt(),b.readUtf(80),b.readBoolean());}
        public static void handle(Snapshot p,IPayloadContext context){context.enqueueWork(()->NetworkHandler.puppetSnapshot.accept(p));}
    }
    private static void edit(ServerPlayer player,Edit p) {
        if(!(player.level().getEntity(p.entity) instanceof EntityCustomNpc npc)) {
            PacketDistributor.sendToPlayer(player,new Snapshot(p.entity,new CompoundTag(),"denied",false));return;
        }
        PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();String error="";
        if(player.getMainHandItem().getItem()!=CustomItems.wand||player.distanceToSqr(npc)>4096
            ||!CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.NPC_ADVANCED))error="denied";
        else if(p.operation!=READ&&p.operation!=SAVE&&p.operation!=PLAY&&p.operation!=PAUSE&&p.operation!=STOP)error="invalid";
        else if(!supported(npc))error="model";
        else if(p.operation!=READ&&state.storageUnavailable)error="storage";
        else if(p.operation!=READ&&state.unreadable!=null)error="corrupt";
        else if(p.operation!=READ&&p.revision!=state.revision)error="conflict";
        else if(p.operation==SAVE) {
            if(p.data==null)error="invalid";
            else try {
                PuppetState next=PuppetNbt.read(p.data);next.revision=state.revision+1;
                if((!next.clip.events().equals(state.clip.events())||!scriptBindings(next).equals(scriptBindings(state)))
                    &&!CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.TOOL_SCRIPTER))error="denied";
                else {((PuppetState.Access)npc).cnpclines$puppet(next);state=next;}
            } catch(IllegalArgumentException ex){error="invalid";}
        } else if(p.operation==PLAY) {
            if(!state.enabled)error="disabled";
            else {
                long now=npc.level().getGameTime();var behavior=state.behaviors;
                if(behavior.suspended&&(!behavior.base.stopped||behavior.overlay!=null)){if(!behavior.base.stopped)behavior.base.play(now);}
                else {behavior.manual=true;behavior.overlay=null;}
                behavior.suspended=false;if(state.player.time>=behavior.active(state).duration())state.player.time=0;state.player.play(now);
            }
        } else if(p.operation==PAUSE) {
            PuppetRuntime.tick(npc,state,npc.level().getGameTime());state.player.playing=false;state.behaviors.base.playing=false;state.behaviors.suspended=true;
        } else if(p.operation==STOP) {
            state.player.stop();state.behaviors.base.stop();state.behaviors.suspended=true;state.behaviors.overlay=null;state.behaviors.manual=false;
        }
        CompoundTag snapshot=new CompoundTag();
        if(!error.equals("denied"))PuppetNbt.writeSpawn(state,snapshot);
        PacketDistributor.sendToPlayer(player,new Snapshot(npc.getId(),snapshot,error,p.operation==SAVE&&error.isEmpty()));
        if(error.isEmpty()&&p.operation!=READ)
            PacketDistributor.sendToPlayersTrackingEntity(npc,new Snapshot(npc.getId(),snapshot,"",false));
    }
    public static boolean supported(EntityCustomNpc npc) {
        return (npc.getType()==CustomEntities.entityCustomNpc||npc.getType()==CustomEntities.entityNpcAlex)&&!npc.modelData.hasEntity();
    }
    private static java.util.Map<PuppetBehaviors.Slot,java.util.List<PuppetAnimation.ScriptEvent>> scriptBindings(PuppetState state) {
        var events=new java.util.EnumMap<PuppetBehaviors.Slot,java.util.List<PuppetAnimation.ScriptEvent>>(PuppetBehaviors.Slot.class);
        state.behaviors.bindings.forEach((slot,binding)->{if(!binding.clip().events().isEmpty())events.put(slot,binding.clip().events());});return events;
    }
    public static void broadcast(noppes.npcs.entity.EntityNPCInterface npc,PuppetState state) {
        CompoundTag snapshot=new CompoundTag();PuppetNbt.writeSpawn(state,snapshot);
        PacketDistributor.sendToPlayersTrackingEntity(npc,new Snapshot(npc.getId(),snapshot,"",false));
    }
    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Edit.TYPE,Edit.STREAM_CODEC,Edit::handle);
        registrar.playToClient(Snapshot.TYPE,Snapshot.STREAM_CODEC,Snapshot::handle);
    }
    private PuppetPackets() {}
}
