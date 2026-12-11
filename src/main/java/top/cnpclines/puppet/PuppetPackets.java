package top.cnpclines.puppet;

import java.util.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.entity.*;
import top.cnpclines.network.NetworkHandler;

public final class PuppetPackets {
    public static final int READ=0,SAVE=1,PLAY=2,PAUSE=3,STOP=4;
    public static final class Edit implements IMessage {
        private int entity,operation,revision;private NBTTagCompound data;
        public Edit(){}
        public Edit(int entity,int operation,int revision,NBTTagCompound data){this.entity=entity;this.operation=operation;this.revision=revision;this.data=data;}
        @Override public void toBytes(ByteBuf b){b.writeInt(entity);b.writeByte(operation);b.writeInt(revision);ByteBufUtils.writeTag(b,data);}
        @Override public void fromBytes(ByteBuf b){entity=b.readInt();operation=b.readUnsignedByte();revision=b.readInt();data=ByteBufUtils.readTag(b);}
        public static final class Handler implements IMessageHandler<Edit,IMessage>{public IMessage onMessage(Edit p,MessageContext context){EntityPlayerMP player=context.getServerHandler().player;player.getServerWorld().addScheduledTask(()->handle(p,player));return null;}}
    }
    public static final class Snapshot implements IMessage {
        private int entity;private NBTTagCompound data;private String error;private boolean saved;
        public Snapshot(){}
        public Snapshot(int entity,NBTTagCompound data,String error,boolean saved){this.entity=entity;this.data=data;this.error=error;this.saved=saved;}
        public int entity(){return entity;} public NBTTagCompound data(){return data;} public String error(){return error;} public boolean saved(){return saved;}
        @Override public void toBytes(ByteBuf b){b.writeInt(entity);ByteBufUtils.writeTag(b,data);ByteBufUtils.writeUTF8String(b,error);b.writeBoolean(saved);}
        @Override public void fromBytes(ByteBuf b){entity=b.readInt();data=ByteBufUtils.readTag(b);error=ByteBufUtils.readUTF8String(b);saved=b.readBoolean();}
        public static final class Handler implements IMessageHandler<Snapshot,IMessage>{public IMessage onMessage(Snapshot p,MessageContext context){NetworkHandler.puppetSnapshot.accept(p);return null;}}
    }
    private static void handle(Edit p,EntityPlayerMP player){
        Entity entity=player.world.getEntityByID(p.entity);if(!(entity instanceof EntityCustomNpc))return;EntityCustomNpc npc=(EntityCustomNpc)entity;PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();String error="";
        if(player.getHeldItemMainhand().getItem()!=CustomItems.wand||player.getDistanceSq(npc)>4096||!CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.NPC_ADVANCED))error="denied";
        else if(!supported(npc))error="model";
        else if(p.operation!=READ&&(state.storageUnavailable||state.unreadable!=null))error="storage";
        else if(p.operation!=READ&&p.revision!=state.revision)error="conflict";
        else if(p.operation==SAVE){
            try{PuppetState next=PuppetNbt.read(p.data);next.revision=state.revision+1;
                if((!next.clip.events().equals(state.clip.events())||!scriptBindings(next).equals(scriptBindings(state)))&&!CustomNpcsPermissions.hasPermission(player,CustomNpcsPermissions.TOOL_SCRIPTER))error="denied";
                else{((PuppetState.Access)npc).cnpclines$puppet(next);state=next;}
            }catch(IllegalArgumentException ex){error="invalid";}
        }else if(p.operation==PLAY){
            if(!state.enabled)error="disabled";else{long now=npc.world.getTotalWorldTime();PuppetBehaviors behavior=state.behaviors;
                if(behavior.suspended&&(!behavior.base.stopped||behavior.overlay!=null)){if(!behavior.base.stopped)behavior.base.play(now);}else{behavior.manual=true;behavior.overlay=null;}
                behavior.suspended=false;if(state.player.time>=behavior.active(state).duration())state.player.time=0;state.player.play(now);
            }
        }else if(p.operation==PAUSE){PuppetRuntime.tick(npc,state,npc.world.getTotalWorldTime());state.player.playing=false;state.behaviors.base.playing=false;state.behaviors.suspended=true;}
        else if(p.operation==STOP){state.player.stop();state.behaviors.base.stop();state.behaviors.suspended=true;state.behaviors.overlay=null;state.behaviors.manual=false;}
        else if(p.operation!=READ)error="invalid";
        NBTTagCompound snapshot=new NBTTagCompound();if(!error.equals("denied"))PuppetNbt.writeSpawn(state,snapshot);
        NetworkHandler.INSTANCE.sendTo(new Snapshot(npc.getEntityId(),snapshot,error,p.operation==SAVE&&error.isEmpty()),player);
        if(error.isEmpty()&&p.operation!=READ)NetworkHandler.INSTANCE.sendToAllTracking(new Snapshot(npc.getEntityId(),snapshot,"",false),npc);
    }
    public static boolean supported(EntityCustomNpc npc){return (npc.getClass()==EntityCustomNpc.class||npc.getClass()==EntityNpcAlex.class)&&npc.modelData.getEntityClass()==null;}
    private static Map<PuppetBehaviors.Slot,List<PuppetAnimation.ScriptEvent>> scriptBindings(PuppetState state){Map<PuppetBehaviors.Slot,List<PuppetAnimation.ScriptEvent>> events=new EnumMap<>(PuppetBehaviors.Slot.class);state.behaviors.bindings.forEach((slot,binding)->{if(!binding.clip().events().isEmpty())events.put(slot,binding.clip().events());});return events;}
    public static void broadcast(EntityNPCInterface npc,PuppetState state){NBTTagCompound snapshot=new NBTTagCompound();PuppetNbt.writeSpawn(state,snapshot);NetworkHandler.INSTANCE.sendToAllTracking(new Snapshot(npc.getEntityId(),snapshot,"",false),npc);}
    public static void register(){NetworkHandler.INSTANCE.registerMessage(Edit.Handler.class,Edit.class,7,Side.SERVER);NetworkHandler.INSTANCE.registerMessage(Snapshot.Handler.class,Snapshot.class,8,Side.CLIENT);}
    private PuppetPackets(){}
}
