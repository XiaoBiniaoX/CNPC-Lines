package top.cnpclines.puppet;

import java.util.*;
import noppes.npcs.api.event.NpcEvent;
import noppes.npcs.controllers.ScriptContainer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataScript;

/** The only script dispatch path. Local preview clocks never call this dispatcher. */
public final class PuppetRuntime {
    public static final class TimelineEvent extends NpcEvent {
        public final String eventId,playbackInstanceId,clipName;public final long loopIndex;public final int tick;
        public TimelineEvent(EntityNPCInterface npc,PuppetAnimation.Player player,PuppetAnimation.Clip clip,PuppetAnimation.Occurrence occurrence){super(npc.wrappedNPC);eventId=occurrence.event().id().toString();playbackInstanceId=player.instance.toString();clipName=clip.name();loopIndex=occurrence.loop();tick=occurrence.event().tick();}
    }
    public static void tick(EntityNPCInterface npc,PuppetState state,long now){
        if(!state.enabled||npc.isDead||!npc.isEntityAlive())return;PuppetBehaviors behavior=state.behaviors;behavior.now=now;PuppetBehaviors.Slot previous=behavior.baseSlot;
        if(!npc.world.isRemote&&!behavior.suspended&&!behavior.bindings.isEmpty())behavior.observeMovement(npc,state,now);
        PuppetBehaviors.Binding movement=behavior.bindings.get(behavior.baseSlot),action=behavior.bindings.get(behavior.overlay);
        if(movement!=null)behavior.base.rate=movement.rate();state.player.rate=action==null?1:action.rate();
        List<PuppetAnimation.Occurrence> baseEvents=movement==null?Collections.emptyList():behavior.base.update(now,movement.clip());PuppetAnimation.Clip active=behavior.active(state);List<PuppetAnimation.Occurrence> crossed=state.player.update(now,active);
        if(!npc.world.isRemote){
            if(movement!=null)dispatch(npc,state,behavior.base,movement.clip(),baseEvents);dispatch(npc,state,state.player,active,crossed);
            if(((PuppetState.Access)npc).cnpclines$puppet()!=state||!state.enabled||npc.isDead||!npc.isEntityAlive())return;
            if(action!=null&&state.player.finished&&action.end()==PuppetBehaviors.End.HOLD)state.player.stopped=false;
            if(action!=null&&state.player.finished&&action.end()!=PuppetBehaviors.End.HOLD){if(action.end()==PuppetBehaviors.End.SWITCH&&behavior.bindings.containsKey(action.next()))behavior.trigger(npc,state,action.next(),0);else{behavior.overlay=null;behavior.interrupted=false;state.player.stop();}PuppetPackets.broadcast(npc,state);}
            else if(previous!=behavior.baseSlot)PuppetPackets.broadcast(npc,state);
        }
    }
    private static void dispatch(EntityNPCInterface npc,PuppetState state,PuppetAnimation.Player player,PuppetAnimation.Clip clip,List<PuppetAnimation.Occurrence> crossed){
        UUID instance=player.instance;boolean playing=player.playing;for(PuppetAnimation.Occurrence occurrence:crossed){
            if(!player.instance.equals(instance)||player.playing!=playing||!state.enabled||((PuppetState.Access)npc).cnpclines$puppet()!=state||npc.isDead||!npc.isEntityAlive())break;
            PuppetAnimation.ScriptEvent event=occurrence.event();List<ScriptContainer> containers=state.scripts.computeIfAbsent(event,id->{DataScript handler=new DataScript(npc);handler.setEnabled(true);handler.setLanguage(event.language());for(String source:event.scripts()){ScriptContainer tab=new ScriptContainer(handler);tab.script=source;handler.getScripts().add(tab);}return handler.getScripts();});
            for(ScriptContainer container:containers){
                if(!player.instance.equals(instance)||player.playing!=playing||!state.enabled||((PuppetState.Access)npc).cnpclines$puppet()!=state||npc.isDead||!npc.isEntityAlive())break;
                container.run("timeline",new TimelineEvent(npc,player,clip,occurrence));
            }
        }
    }
    private PuppetRuntime(){}
}
