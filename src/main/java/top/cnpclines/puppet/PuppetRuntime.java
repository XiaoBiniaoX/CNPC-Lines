package top.cnpclines.puppet;

import noppes.npcs.api.event.NpcEvent;
import noppes.npcs.controllers.ScriptContainer;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataScript;

/** The only script dispatch path. Client clocks and timeline scrubbing only evaluate poses. */
public final class PuppetRuntime {
    public static final class TimelineEvent extends NpcEvent {
        public final String eventId,playbackInstanceId,clipName;
        public final long loopIndex;
        public final int tick;
        public TimelineEvent(EntityNPCInterface npc,PuppetAnimation.Player player,PuppetAnimation.Clip clip,PuppetAnimation.Occurrence occurrence) {
            super(npc.wrappedNPC);eventId=occurrence.event().id().toString();playbackInstanceId=player.instance.toString();
            clipName=clip.name();loopIndex=occurrence.loop();tick=occurrence.event().tick();
        }
    }
    public static void tick(EntityNPCInterface npc,PuppetState state,long now) {
        if(!state.enabled||npc.isRemoved()||!npc.isAlive())return;
        var behavior=state.behaviors;behavior.now=now;var previous=behavior.baseSlot;
        if(!npc.level().isClientSide&&!behavior.suspended&&!behavior.bindings.isEmpty())behavior.observeMovement(npc,state,now);
        var movement=behavior.bindings.get(behavior.baseSlot);var action=behavior.bindings.get(behavior.overlay);
        if(movement!=null)behavior.base.rate=movement.rate();state.player.rate=action==null?1:action.rate();
        var baseEvents=movement==null?java.util.List.<PuppetAnimation.Occurrence>of():behavior.base.update(now,movement.clip());
        var active=behavior.active(state);var crossed=state.player.update(now,active);
        // Stable order: clocks and pose evaluation, native behavior notification, base scripts, overlay scripts.
        if(!npc.level().isClientSide) {
            if(movement!=null)dispatch(npc,state,behavior.base,movement.clip(),baseEvents);
            dispatch(npc,state,state.player,active,crossed);
            if(action!=null&&state.player.finished&&action.end()==PuppetBehaviors.End.HOLD)state.player.stopped=false;
            if(action!=null&&state.player.finished&&action.end()!=PuppetBehaviors.End.HOLD) {
                if(action.end()==PuppetBehaviors.End.SWITCH&&behavior.bindings.containsKey(action.next()))behavior.trigger(npc,state,action.next(),0);
                else {behavior.overlay=null;behavior.interrupted=false;state.player.stop();}
                PuppetPackets.broadcast(npc,state);
            } else if(previous!=behavior.baseSlot)PuppetPackets.broadcast(npc,state);
        }
    }
    private static void dispatch(EntityNPCInterface npc,PuppetState state,PuppetAnimation.Player player,PuppetAnimation.Clip clip,java.util.List<PuppetAnimation.Occurrence> crossed) {
        var instance=player.instance;
        for(var occurrence:crossed) {
            if(!player.instance.equals(instance)||((PuppetState.Access)npc).cnpclines$puppet()!=state||npc.isRemoved()||!npc.isAlive())break;
            var event=occurrence.event();
            var containers=state.scripts.computeIfAbsent(event,id->{
                DataScript handler=new DataScript(npc);handler.setEnabled(true);handler.setLanguage(event.language());
                for(String source:event.scripts()) {var tab=new ScriptContainer(handler);tab.script=source;handler.getScripts().add(tab);}
                return handler.getScripts();
            });
            for(var container:containers)container.run("timeline",new TimelineEvent(npc,player,clip,occurrence));
        }
    }
    private PuppetRuntime() {}
}
