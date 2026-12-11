package top.cnpclines.puppet;

import java.util.*;
import net.minecraftforge.fml.common.Loader;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpclines.puppet.PuppetAnimation.Clip;
import top.cnpclines.puppet.PuppetAnimation.Pose;

/** Observes actual native behavior; never causes damage or shoots. */
public final class PuppetBehaviors {
    public enum Slot {
        PROJECTILE,MELEE,IDLE,WALK,JUMP,LANDING,SPRINT_START,SPRINT_LOOP,SPRINT_JUMP,SPRINT_LANDING,SPRINT_STOP;
        public boolean sprint(){return ordinal()>=SPRINT_START.ordinal();} public boolean attack(){return this==PROJECTILE||this==MELEE;}
    }
    public enum Mask {FULL,UPPER,LOWER,CUSTOM;
        public boolean includes(SkeletonDefinition bone,Set<String> custom){
            boolean leg=bone==SkeletonDefinition.RIGHT_LEG||bone==SkeletonDefinition.RIGHT_KNEE||bone==SkeletonDefinition.RIGHT_FOOT||bone==SkeletonDefinition.LEFT_LEG||bone==SkeletonDefinition.LEFT_KNEE||bone==SkeletonDefinition.LEFT_FOOT;
            switch(this){case FULL:return true;case UPPER:return !leg&&bone!=SkeletonDefinition.ROOT;case LOWER:return leg;default:return custom.contains(bone.id);}
        }
    }
    public enum End {HOLD,RESTORE,SWITCH}
    public static final class Marker {
        private final UUID id;private final int tick,order;private final boolean interruptible;
        public Marker(UUID id,int tick,int order,boolean interruptible){this.id=id;this.tick=tick;this.order=order;this.interruptible=interruptible;}
        public UUID id(){return id;} public int tick(){return tick;} public int order(){return order;} public boolean interruptible(){return interruptible;}
        @Override public boolean equals(Object other){if(!(other instanceof Marker))return false;Marker m=(Marker)other;return id.equals(m.id)&&tick==m.tick&&order==m.order&&interruptible==m.interruptible;}
        @Override public int hashCode(){return Objects.hash(id,tick,order,interruptible);}
    }
    public static final class Binding {
        private final Clip clip;private final int priority,transition;private final boolean interruptible,repeat;private final Mask mask;private final Set<String> bones;private final float rate;private final End end;private final Slot next;
        public Binding(Clip clip,int priority,boolean interruptible,boolean repeat,int transition,Mask mask,Set<String> bones,float rate,End end,Slot next){this.clip=clip;this.priority=priority;this.interruptible=interruptible;this.repeat=repeat;this.transition=transition;this.mask=mask;this.bones=Collections.unmodifiableSet(new HashSet<>(bones));this.rate=rate;this.end=end;this.next=next;}
        public Clip clip(){return clip;} public int priority(){return priority;} public boolean interruptible(){return interruptible;} public boolean repeat(){return repeat;}
        public int transition(){return transition;} public Mask mask(){return mask;} public Set<String> bones(){return bones;} public float rate(){return rate;} public End end(){return end;} public Slot next(){return next;}
        @Override public boolean equals(Object other){if(!(other instanceof Binding))return false;Binding b=(Binding)other;return clip.equals(b.clip)&&priority==b.priority&&interruptible==b.interruptible&&repeat==b.repeat&&transition==b.transition&&mask==b.mask&&bones.equals(b.bones)&&Float.compare(rate,b.rate)==0&&end==b.end&&next==b.next;}
        @Override public int hashCode(){return Objects.hash(clip,priority,interruptible,repeat,transition,mask,bones,rate,end,next);}
    }
    public static boolean sprintAvailable(){return Loader.isModLoaded("npcpathfindinglegacy");}
    public static Binding defaults(Slot slot,Clip clip){return new Binding(clip,slot.attack()?30:slot.sprint()?15:slot==Slot.IDLE?0:10,true,true,4,slot.attack()?Mask.UPPER:Mask.FULL,Collections.emptySet(),1,End.RESTORE,Slot.IDLE);}
    public final EnumMap<Slot,Binding> bindings=new EnumMap<>(Slot.class);
    public final PuppetAnimation.Player base=new PuppetAnimation.Player();
    public Slot baseSlot,overlay;public boolean manual,suspended,initialized,grounded,sprinting,interrupted;public double x,y,z;
    public long baseChanged,overlayChanged,lastMelee=Long.MIN_VALUE,lastProjectile=Long.MIN_VALUE;public int meleeIndex;public UUID lastMarker;
    public String notification="",debug="";public long eventTick,now;
    public final EnumMap<SkeletonDefinition,Pose> baseFrom=new EnumMap<>(SkeletonDefinition.class),overlayFrom=new EnumMap<>(SkeletonDefinition.class);
    public Clip active(PuppetState state){return overlay==null?state.clip:bindings.get(overlay).clip();}
    public Pose pose(PuppetState state,SkeletonDefinition bone,double partial,long now){
        Binding movement=bindings.get(baseSlot),action=bindings.get(overlay);Pose result=movement==null?Pose.BIND:base.pose(partial,movement.clip(),bone.id);
        if(movement!=null&&movement.transition()>0&&baseFrom.containsKey(bone))result=blend(baseFrom.get(bone),result,(float)Math.min(1,(now-baseChanged+partial)/movement.transition()));
        if((manual||action!=null)&&!state.player.stopped&&(action==null||action.mask().includes(bone,action.bones()))){Pose target=state.player.pose(partial,active(state),bone.id);float weight=action==null||action.transition()==0?1:(float)Math.min(1,(now-overlayChanged+partial)/action.transition());result=blend(overlayFrom.getOrDefault(bone,result),target,weight);}
        return bindings.isEmpty()?state.player.pose(partial,state.clip,bone.id):result;
    }
    private static Pose blend(Pose a,Pose b,float weight){
        if(weight>=1)return b;
        float[] values=a.values();for(int n=0;n<values.length;n++){float delta=b.value(n)-values[n];if(n<3)delta=(delta%360+540)%360-180;values[n]+=delta*weight;}return Pose.from(values);
    }
    public void startBase(PuppetState state,Slot slot,long now){Binding next=bindings.get(slot);if(slot==baseSlot&&(next==null||!base.stopped))return;for(SkeletonDefinition bone:SkeletonDefinition.values())baseFrom.put(bone,pose(state,bone,0,now));baseSlot=slot;baseChanged=now;base.stop();if(next!=null)base.play(now);}
    public boolean trigger(EntityNPCInterface npc,PuppetState state,Slot slot,int at){
        Binding next=bindings.get(slot);if(next==null||suspended||!state.enabled)return false;Binding old=bindings.get(overlay);
        if(old!=null&&!state.player.finished&&(!old.interruptible()||next.priority()<old.priority()||overlay==slot&&!next.repeat()))return false;
        long now=npc.world.getTotalWorldTime();for(SkeletonDefinition bone:SkeletonDefinition.values())overlayFrom.put(bone,pose(state,bone,0,now));
        interrupted=old!=null&&!state.player.finished;overlay=slot;manual=false;overlayChanged=now;state.player.stop();state.player.time=at;state.player.play(now);return true;
    }
    public static void melee(EntityNPCInterface npc,boolean cancelled){
        if(npc.world.isRemote)return;PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();PuppetBehaviors runtime=state.behaviors;Binding binding=runtime.bindings.get(Slot.MELEE);if(!state.enabled||binding==null)return;
        long now=npc.world.getTotalWorldTime();List<Marker> markers=binding.clip().markers();long gap=runtime.lastMelee==Long.MIN_VALUE?Long.MAX_VALUE:now-runtime.lastMelee;
        if(gap>binding.clip().maxAttackGap()||runtime.meleeIndex>=markers.size())runtime.meleeIndex=0;
        if(gap<binding.clip().minAttackGap()){runtime.debug="Actual melee earlier than configured minimum: "+gap;return;}
        Marker marker=markers.isEmpty()?null:markers.get(runtime.meleeIndex++);runtime.lastMelee=now;runtime.eventTick=now;runtime.notification=cancelled?"melee_cancelled":"melee_attempt";runtime.lastMarker=marker==null?null:marker.id();
        if(cancelled){if(marker!=null&&marker.interruptible()&&runtime.overlay==Slot.MELEE){runtime.overlay=null;state.player.stop();}PuppetPackets.broadcast(npc,state);return;}
        int time=marker==null?0:marker.tick();if(runtime.overlay==Slot.MELEE)runtime.debug="Melee corrected from "+state.player.time+" to actual marker "+time;
        runtime.trigger(npc,state,Slot.MELEE,time);PuppetPackets.broadcast(npc,state);
    }
    public static void projectile(EntityNPCInterface npc){
        if(npc.world.isRemote)return;PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();PuppetBehaviors runtime=state.behaviors;long now=npc.world.getTotalWorldTime();Binding binding=runtime.bindings.get(Slot.PROJECTILE);
        if(binding==null||runtime.lastProjectile==now)return;runtime.lastProjectile=now;runtime.eventTick=now;runtime.notification="projectile_launched";if(runtime.trigger(npc,state,Slot.PROJECTILE,binding.clip().projectileAnchor()))PuppetPackets.broadcast(npc,state);
    }
    public void observeMovement(EntityNPCInterface npc,PuppetState state,long now){
        if(!initialized){x=npc.posX;y=npc.posY;z=npc.posZ;grounded=npc.onGround;sprinting=npc.isSprinting();initialized=true;}
        double dx=npc.posX-x,dz=npc.posZ-z;boolean moving=dx*dx+dz*dz>.000025,sprint=sprintAvailable()&&npc.isSprinting()&&moving;Slot next;
        if(grounded&&!npc.onGround&&npc.motionY>0)next=sprint?Slot.SPRINT_JUMP:Slot.JUMP;
        else if(!grounded&&npc.onGround)next=sprint?Slot.SPRINT_LANDING:Slot.LANDING;
        else if(sprint&&!sprinting)next=Slot.SPRINT_START;else if(!sprint&&sprinting)next=Slot.SPRINT_STOP;
        else if(!npc.onGround)next=sprint?Slot.SPRINT_JUMP:Slot.JUMP;else next=sprint?Slot.SPRINT_LOOP:moving?Slot.WALK:Slot.IDLE;
        boolean transientSlot=baseSlot==Slot.JUMP||baseSlot==Slot.SPRINT_JUMP||baseSlot==Slot.LANDING||baseSlot==Slot.SPRINT_LANDING||baseSlot==Slot.SPRINT_START||baseSlot==Slot.SPRINT_STOP;
        if(!transientSlot||base.finished||next==Slot.JUMP||next==Slot.SPRINT_JUMP||next==Slot.LANDING||next==Slot.SPRINT_LANDING){if(!bindings.containsKey(next)&&npc.onGround)next=moving?Slot.WALK:Slot.IDLE;startBase(state,next,now);}
        x=npc.posX;y=npc.posY;z=npc.posZ;grounded=npc.onGround;sprinting=sprint;
    }
}
