package top.cnpclines.puppet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * 自有动画协议；实体永久根由PuppetStorage调用CNPCPlus公开API分离。
 * 不读写原生木偶字段、普通脚本或CNPCPlus引用。
 */
public final class PuppetNbt {
    public static final String ROOT="cnpclines:puppet";
    private static final String[] CHANNELS={"RX","RY","RZ","SX","SY","SZ","OX","OY","OZ","Bend","Twist","BendPosition","Distribution","PX","PY","PZ","SideBend"};

    /** v4逐Key保存互斥曲线；v1-v3保留原预设与通道/旋转语义。播放时钟不存盘。 */
    public static CompoundTag write(PuppetState state) {
        CompoundTag tag=new CompoundTag();
        tag.putInt("SchemaVersion",4); tag.putBoolean("Enabled",state.enabled);
        tag.putInt("Revision",state.revision);
        tag.putString("Name",state.clip.name()); tag.putInt("Duration",state.clip.duration());
        tag.putBoolean("Loop",state.clip.loop()); tag.putBoolean("Hold",state.clip.hold());
        // v3之前及早期v3没有速度/时间单位；读取默认1倍/game_tick_20，保持旧资源语义。
        tag.putFloat("Speed",state.clip.speed());tag.putString("TimeUnit","game_tick_20");
        ListTag tracks=new ListTag();
        state.clip.tracks().forEach((bone,keys)->{
            CompoundTag track=new CompoundTag();track.putString("Bone",bone);track.put("Keys",writeKeys(keys));tracks.add(track);
        });
        tag.put("Tracks",tracks);
        // v3可选ScriptEvents：独立NPC脚本轨道；只存源码，控制台、执行器和去重时钟不存盘。
        ListTag events=new ListTag();
        for(var event:state.clip.events()) {
            CompoundTag e=new CompoundTag();e.putString("EventId",event.id().toString());e.putInt("Tick",event.tick());
            e.putBoolean("Enabled",event.enabled());e.putString("ScriptType","NPC");e.putString("Policy",event.policy().name());
            e.putString("Label",event.label());e.putString("Language",event.language());ListTag scripts=new ListTag();
            for(String source:event.scripts())scripts.add(net.minecraft.nbt.StringTag.valueOf(source));
            e.put("Scripts",scripts);events.add(e);
        }
        tag.put("ScriptEvents",events);
        // 资源内的行为锚点/近战标记只描述真实行为对齐位置，绝不存储或触发伤害命令。
        tag.putInt("ProjectileAnchor",state.clip.projectileAnchor());tag.putInt("MinAttackGap",state.clip.minAttackGap());tag.putInt("MaxAttackGap",state.clip.maxAttackGap());
        ListTag markers=new ListTag();for(var marker:state.clip.markers()) {
            CompoundTag m=new CompoundTag();m.putString("Id",marker.id().toString());m.putInt("Tick",marker.tick());m.putInt("Order",marker.order());m.putBoolean("Interruptible",marker.interruptible());markers.add(m);
        }tag.put("AttackMarkers",markers);
        // 行为绑定使用独立片段快照；单片段资源导出不携带绑定集合。
        ListTag bindings=new ListTag();state.behaviors.bindings.forEach((slot,binding)->{
            CompoundTag b=new CompoundTag();b.putString("Slot",slot.name());PuppetState resource=new PuppetState();resource.clip=binding.clip();
            CompoundTag clip=write(resource);clip.remove("Bindings");clip.remove("Enabled");clip.remove("Revision");b.put("Clip",clip);
            b.putInt("Priority",binding.priority());b.putBoolean("Interruptible",binding.interruptible());b.putBoolean("Repeat",binding.repeat());b.putInt("Transition",binding.transition());
            b.putString("Mask",binding.mask().name());ListTag bones=new ListTag();binding.bones().stream().sorted().forEach(id->bones.add(net.minecraft.nbt.StringTag.valueOf(id)));b.put("Bones",bones);
            b.putFloat("Rate",binding.rate());b.putString("End",binding.end().name());b.putString("Next",binding.next().name());bindings.add(b);
        });tag.put("Bindings",bindings);return tag;
    }
    /** 仅写自有通道；无原生木偶、装备或CNPCPlus引用字段。 */
    private static ListTag writeKeys(List<PuppetAnimation.Key> source) {
        ListTag keys=new ListTag();
        for(var key:source) {
            // Optional visual precision keeps legacy whole Tick resources readable; events remain integral.
            CompoundTag k=new CompoundTag();k.putInt("Tick",(int)Math.floor(key.tick()));
            if(key.tick()!=Math.floor(key.tick()))k.putDouble("SubTick",key.tick()-Math.floor(key.tick()));
            k.putString("Interpolation",key.interpolation().name());k.putString("CurveMode",key.curve().mode().name());
            if(key.curve().mode()==PuppetAnimation.CurveMode.EQUATION)k.putString("CurveEquation",key.curve().equation());
            if(key.curve().mode()==PuppetAnimation.CurveMode.VISUAL){k.putFloat("CurveX1",key.curve().x1());k.putFloat("CurveY1",key.curve().y1());k.putFloat("CurveX2",key.curve().x2());k.putFloat("CurveY2",key.curve().y2());}
            k.putInt("Channels",key.channels());k.putBoolean("ShortestRotation",key.shortestRotation());
            float[] values=key.pose().values();
            for(int i=0;i<CHANNELS.length;i++)if(key.has(i))k.putFloat(CHANNELS[i],values[i]);
            keys.add(k);
        }
        return keys;
    }

    /** 外部边界单次校验：网络/磁盘共用，拒绝未知版本、骨骼及无效数值，绝不截断轨道。 */
    public static PuppetState read(CompoundTag tag) {
        if(tag==null || tag.getInt("SchemaVersion")<1 || tag.getInt("SchemaVersion")>4)
            throw new IllegalArgumentException("Unsupported puppet schema");
        int version=tag.getInt("SchemaVersion");
        int duration=tag.getInt("Duration"); String name=tag.getString("Name");
        if(duration<1 || duration>72000 || name.isBlank() || name.length()>80)
            throw new IllegalArgumentException("Invalid clip name or duration");
        float speed=tag.contains("Speed")?tag.getFloat("Speed"):1;
        if(!Float.isFinite(speed)||speed<.05f||speed>20||tag.contains("TimeUnit")&&!tag.getString("TimeUnit").equals("game_tick_20"))
            throw new IllegalArgumentException("Invalid speed or time unit");
        var tracks=new LinkedHashMap<String,List<PuppetAnimation.Key>>();
        if(version==1) {
            if(!MeshDeformer.ARM.equals(tag.getString("Bone")))throw new IllegalArgumentException("Unsupported v1 bone");
            tracks.put(MeshDeformer.ARM,readKeys(tag,duration,13,version));
        } else {
            ListTag source=list(tag,"Tracks",Tag.TAG_COMPOUND,true);
            if(source.size()>SkeletonDefinition.values().length)throw new IllegalArgumentException("Too many tracks");
            int count=0;
            for(int n=0;n<source.size();n++) {
                CompoundTag track=source.getCompound(n);String bone=track.getString("Bone");
                SkeletonDefinition.byId(bone);
                if(tracks.containsKey(bone))throw new IllegalArgumentException("Duplicate bone: "+bone);
                var keys=readKeys(track,duration,CHANNELS.length,version);count+=keys.size();
                if(count>4096)throw new IllegalArgumentException("Too many total keys");
                tracks.put(bone,keys);
            }
        }
        var events=new ArrayList<PuppetAnimation.ScriptEvent>();
        var ids=new java.util.HashSet<java.util.UUID>();int scriptSize=0;
        ListTag eventTags=list(tag,"ScriptEvents",Tag.TAG_COMPOUND,false);
        if(eventTags.size()>128)throw new IllegalArgumentException("Too many script events");
        for(int n=0;n<eventTags.size();n++) {
            CompoundTag e=eventTags.getCompound(n);var id=java.util.UUID.fromString(e.getString("EventId"));int time=e.getInt("Tick");
            String label=e.getString("Label"),language=e.getString("Language");
            if(!ids.add(id)||time<0||time>duration||!e.getString("ScriptType").equals("NPC")||label.length()>80||language.isBlank()||language.length()>64)
                throw new IllegalArgumentException("Invalid NPC script event: "+id);
            ListTag tabs=list(e,"Scripts",Tag.TAG_STRING,false);if(tabs.size()>40)throw new IllegalArgumentException("Too many script tabs");
            var sources=new ArrayList<String>();
            for(int tab=0;tab<tabs.size();tab++) {String source=tabs.getString(tab);scriptSize+=source.length();sources.add(source);}
            if(scriptSize>262144)throw new IllegalArgumentException("Script source exceeds 262144 characters");
            events.add(new PuppetAnimation.ScriptEvent(id,time,e.getBoolean("Enabled"),PuppetAnimation.ExecutionPolicy.valueOf(e.getString("Policy")),label,language,sources));
        }
        int anchor=tag.getInt("ProjectileAnchor"),min=tag.getInt("MinAttackGap"),max=tag.contains("MaxAttackGap")?tag.getInt("MaxAttackGap"):20;
        if(anchor<0||anchor>duration||min<0||max<Math.max(1,min)||max>72000)throw new IllegalArgumentException("Invalid behavior anchor/attack interval");
        var markers=new ArrayList<PuppetBehaviors.Marker>();var markerIds=new java.util.HashSet<java.util.UUID>();var orders=new java.util.HashSet<Integer>();
        ListTag markerTags=list(tag,"AttackMarkers",Tag.TAG_COMPOUND,false);if(markerTags.size()>64)throw new IllegalArgumentException("Too many attack markers");
        for(int n=0;n<markerTags.size();n++) {
            CompoundTag m=markerTags.getCompound(n);var id=java.util.UUID.fromString(m.getString("Id"));int time=m.getInt("Tick"),order=m.getInt("Order");
            if(!markerIds.add(id)||!orders.add(order)||time<0||time>duration||order<0||order>63)throw new IllegalArgumentException("Invalid attack marker");
            markers.add(new PuppetBehaviors.Marker(id,time,order,m.getBoolean("Interruptible")));
        }
        PuppetState state=new PuppetState(); state.enabled=tag.getBoolean("Enabled");
        state.revision=Math.max(0,tag.getInt("Revision"));
        state.clip=new PuppetAnimation.Clip(name,duration,tracks,tag.getBoolean("Loop"),tag.getBoolean("Hold"),speed,events,markers,anchor,min,max);
        ListTag bindings=list(tag,"Bindings",Tag.TAG_COMPOUND,false);
        if(bindings.size()>PuppetBehaviors.Slot.values().length)throw new IllegalArgumentException("Too many behavior bindings");
        for(int n=0;n<bindings.size();n++) {
            CompoundTag b=bindings.getCompound(n),clip=b.getCompound("Clip");var slot=PuppetBehaviors.Slot.valueOf(b.getString("Slot"));
            if(clip.contains("Bindings"))throw new IllegalArgumentException("Nested NPC bindings are not clip resources");
            int priority=b.getInt("Priority"),transition=b.getInt("Transition");float rate=b.getFloat("Rate");
            if(state.behaviors.bindings.containsKey(slot)||priority<0||priority>1000||transition<0||transition>1200||!Float.isFinite(rate)||rate<.05f||rate>20)
                throw new IllegalArgumentException("Invalid behavior binding: "+slot);
            var bones=new java.util.HashSet<String>();ListTag mask=list(b,"Bones",Tag.TAG_STRING,false);
            for(int i=0;i<mask.size();i++){String id=mask.getString(i);SkeletonDefinition.byId(id);bones.add(id);}
            state.behaviors.bindings.put(slot,new PuppetBehaviors.Binding(read(clip).clip,priority,b.getBoolean("Interruptible"),b.getBoolean("Repeat"),transition,
                PuppetBehaviors.Mask.valueOf(b.getString("Mask")),bones,rate,PuppetBehaviors.End.valueOf(b.getString("End")),PuppetBehaviors.Slot.valueOf(b.getString("Next"))));
        }
        return state;
    }

    /** 独立JSON资源复用同一自有NBT结构与边界校验，不包含NPC驱动、Revision、外置引用或运行时。 */
    public static String writeResource(PuppetAnimation.Clip clip,String model) {
        return new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(
            net.minecraft.nbt.NbtOps.INSTANCE.convertTo(com.mojang.serialization.JsonOps.INSTANCE,resourceTag(clip,model)));
    }
    public static CompoundTag resourceTag(PuppetAnimation.Clip clip,String model) {
        PuppetState resource=new PuppetState();resource.clip=clip;
        CompoundTag tag=write(resource);tag.remove("Enabled");tag.remove("Revision");tag.remove("Bindings");tag.putString("ModelType",model);
        return tag;
    }
    /** JSON只转换表示层；Schema/BoneId/通道仍由read验证一次。模型不匹配明确拒绝，当前草稿不变。 */
    public static PuppetAnimation.Clip readResource(String json,String model) {
        var converted=com.mojang.serialization.JsonOps.INSTANCE.convertTo(net.minecraft.nbt.NbtOps.INSTANCE,
            com.google.gson.JsonParser.parseString(json));
        if(!(converted instanceof CompoundTag tag))throw new IllegalArgumentException("Expected an animation object");
        if(!model.equals(tag.getString("ModelType")))throw new IllegalArgumentException("Incompatible ModelType: "+tag.getString("ModelType"));
        return read(tag).clip;
    }
    /** 兼容来源不带ModelType的旧SNBT；有模型标签时必须匹配，绝不导入NPC状态。 */
    public static PuppetAnimation.Clip readResource(CompoundTag tag,String model) {
        if(tag.contains("ModelType")&&!model.equals(tag.getString("ModelType")))throw new IllegalArgumentException("Incompatible ModelType: "+tag.getString("ModelType"));
        return read(tag).clip;
    }
    /** 网络与磁盘共用一次边界校验；旧v1新增通道取绑定值，未知轨道拒绝而非静默丢失。 */
    private static List<PuppetAnimation.Key> readKeys(CompoundTag track,int duration,int channelCount,int version) {
        ListTag keys=list(track,"Keys",Tag.TAG_COMPOUND,true);
        if(keys.size()>512) throw new IllegalArgumentException("Too many keys");
        var list=new ArrayList<PuppetAnimation.Key>();double previous=-1;int used=0;
        for(int n=0;n<keys.size();n++) {
            CompoundTag k=keys.getCompound(n);double fraction=k.getDouble("SubTick"),tick=k.getInt("Tick")+fraction;
            int channels=version<3?PuppetAnimation.ALL_CHANNELS:k.getInt("Channels");
            if(channels<=0||(channels&~PuppetAnimation.ALL_CHANNELS)!=0)throw new IllegalArgumentException("Invalid channel mask");
            if(!Double.isFinite(fraction)||fraction<0||fraction>=1||tick<0||tick<previous||tick>duration||(tick==previous&&(used&channels)!=0))throw new IllegalArgumentException("Invalid key order/overlap");
            used=tick==previous?used|channels:channels;
            previous=tick; float[] values=PuppetAnimation.Pose.BIND.values();
            for(int i=0;i<channelCount;i++) {
                if((channels&(1<<i))==0)continue;
                if(!k.contains(CHANNELS[i],Tag.TAG_ANY_NUMERIC)) throw new IllegalArgumentException("Missing channel");
                values[i]=k.getFloat(CHANNELS[i]);
                // Technical transform ceiling, not an anatomical angle limit.
                if(!Float.isFinite(values[i]) || Math.abs(values[i])>1_000_000)
                    throw new IllegalArgumentException("Non-finite or overflowing transform");
            }
            if(values[11]<0 || values[11]>1 || values[12]<.01f || values[12]>1)
                throw new IllegalArgumentException("Invalid skin weight domain");
            var interpolation=PuppetAnimation.Interpolation.valueOf(k.getString("Interpolation"));var curve=PuppetAnimation.Curve.preset(interpolation);
            if(version>=4&&k.contains("CurveMode"))curve=switch(PuppetAnimation.CurveMode.valueOf(k.getString("CurveMode"))) {
                case PRESET -> PuppetAnimation.Curve.preset(interpolation);
                case EQUATION -> PuppetAnimation.Curve.equation(k.getString("CurveEquation"));
                case VISUAL -> {
                    for(String field:new String[]{"CurveX1","CurveY1","CurveX2","CurveY2"})if(!k.contains(field,Tag.TAG_ANY_NUMERIC))throw new IllegalArgumentException("Missing visual curve control point");
                    yield PuppetAnimation.Curve.visual(k.getFloat("CurveX1"),k.getFloat("CurveY1"),k.getFloat("CurveX2"),k.getFloat("CurveY2"));
                }
            };
            list.add(new PuppetAnimation.Key(tick,PuppetAnimation.Pose.from(values),interpolation,channels,version>=3&&k.getBoolean("ShortestRotation"),curve));
        }
        return list;
    }

    /** getList silently returns empty for a wrong element type; never turn corrupt tracks into empty clips. */
    private static ListTag list(CompoundTag tag,String key,int elementType,boolean required) {
        if(!required&&!tag.contains(key))return new ListTag();
        if(!(tag.get(key) instanceof ListTag value)||!value.isEmpty()&&value.getElementType()!=elementType)
            throw new IllegalArgumentException("Invalid or missing list: "+key);
        return value;
    }

    /** Only Lines' root is changed; unknown/corrupt data is retained verbatim. */
    public static void saveRoot(PuppetState state,CompoundTag npcRoot) {
        npcRoot.put(ROOT,state.unreadable==null?write(state):state.unreadable.copy());
    }
    public static PuppetState loadRoot(CompoundTag npcRoot) {
        if(!npcRoot.contains(ROOT))return new PuppetState();
        try {return read(npcRoot.getCompound(ROOT));}
        catch(IllegalArgumentException ex) {
            PuppetState state=new PuppetState();state.unreadable=npcRoot.get(ROOT).copy();
            com.mojang.logging.LogUtils.getLogger().warn("CNPC Lines puppet data preserved but disabled: {}",ex.getMessage());
            return state;
        }
    }
    /** Transient clocks/transition poses are sent inline, never registered for disk separation. */
    public static void writeSpawn(PuppetState state,CompoundTag root) {
        saveRoot(state,root);
        CompoundTag runtime=new CompoundTag();
        runtime.putDouble("Time",state.player.time);runtime.putBoolean("Playing",state.player.playing);
        runtime.putUUID("Instance",state.player.instance);runtime.putLong("LoopIndex",state.player.loopIndex);runtime.putBoolean("Finished",state.player.finished);
        runtime.putBoolean("Stopped",state.player.stopped);root.put("cnpclines:puppet_runtime",runtime);
        var behavior=state.behaviors;runtime.putBoolean("Manual",behavior.manual);runtime.putBoolean("Suspended",behavior.suspended);
        runtime.putBoolean("Interrupted",behavior.interrupted);runtime.putString("Base",behavior.baseSlot==null?"":behavior.baseSlot.name());runtime.putString("Overlay",behavior.overlay==null?"":behavior.overlay.name());
        runtime.putDouble("BaseTime",behavior.base.time);runtime.putBoolean("BasePlaying",behavior.base.playing);runtime.putBoolean("BaseStopped",behavior.base.stopped);runtime.putBoolean("BaseFinished",behavior.base.finished);
        runtime.putUUID("BaseInstance",behavior.base.instance);runtime.putLong("BaseLoop",behavior.base.loopIndex);runtime.putFloat("Rate",state.player.rate);runtime.putFloat("BaseRate",behavior.base.rate);
        runtime.putLong("BaseAge",Math.max(0,behavior.now-behavior.baseChanged));runtime.putLong("OverlayAge",Math.max(0,behavior.now-behavior.overlayChanged));
        runtime.put("BaseFrom",writePoses(behavior.baseFrom));runtime.put("OverlayFrom",writePoses(behavior.overlayFrom));
        runtime.putString("Notification",behavior.notification);runtime.putString("Debug",behavior.debug);runtime.putLong("EventTick",behavior.eventTick);
        if(behavior.lastMarker!=null)runtime.putUUID("LastMarker",behavior.lastMarker);
        root.putBoolean("cnpclines:puppet_storage_unavailable",state.storageUnavailable);
    }
    /** Server snapshots continue on the client's clock without replaying scripts. */
    public static PuppetState readSpawn(CompoundTag root,long now) {
        PuppetState state=loadRoot(root);
        state.storageUnavailable=root.getBoolean("cnpclines:puppet_storage_unavailable");
        CompoundTag runtime=root.getCompound("cnpclines:puppet_runtime");
        state.player.time=runtime.getDouble("Time");state.player.playing=runtime.getBoolean("Playing");
        if(runtime.hasUUID("Instance"))state.player.instance=runtime.getUUID("Instance");
        state.player.loopIndex=runtime.getLong("LoopIndex");state.player.finished=runtime.getBoolean("Finished");
        var behavior=state.behaviors;behavior.now=now;behavior.manual=runtime.getBoolean("Manual");behavior.suspended=runtime.getBoolean("Suspended");behavior.interrupted=runtime.getBoolean("Interrupted");
        if(!runtime.getString("Base").isEmpty())behavior.baseSlot=PuppetBehaviors.Slot.valueOf(runtime.getString("Base"));
        if(!runtime.getString("Overlay").isEmpty())behavior.overlay=PuppetBehaviors.Slot.valueOf(runtime.getString("Overlay"));
        behavior.base.time=runtime.getDouble("BaseTime");behavior.base.playing=runtime.getBoolean("BasePlaying");behavior.base.stopped=runtime.getBoolean("BaseStopped");behavior.base.finished=runtime.getBoolean("BaseFinished");
        if(runtime.hasUUID("BaseInstance"))behavior.base.instance=runtime.getUUID("BaseInstance");behavior.base.loopIndex=runtime.getLong("BaseLoop");behavior.base.anchor=now;
        state.player.rate=runtime.contains("Rate")?runtime.getFloat("Rate"):1;behavior.base.rate=runtime.contains("BaseRate")?runtime.getFloat("BaseRate"):1;
        behavior.baseChanged=now-runtime.getLong("BaseAge");behavior.overlayChanged=now-runtime.getLong("OverlayAge");
        readPoses(runtime.getList("BaseFrom",Tag.TAG_COMPOUND),behavior.baseFrom);readPoses(runtime.getList("OverlayFrom",Tag.TAG_COMPOUND),behavior.overlayFrom);
        behavior.notification=runtime.getString("Notification");behavior.debug=runtime.getString("Debug");behavior.eventTick=runtime.getLong("EventTick");if(runtime.hasUUID("LastMarker"))behavior.lastMarker=runtime.getUUID("LastMarker");
        state.player.stopped=!root.contains("cnpclines:puppet_runtime")||runtime.getBoolean("Stopped");
        state.player.anchor=now;return state;
    }
    private static ListTag writePoses(java.util.Map<SkeletonDefinition,PuppetAnimation.Pose> poses) {
        ListTag result=new ListTag();poses.forEach((bone,pose)->{CompoundTag p=new CompoundTag();p.putString("Bone",bone.id);float[] values=pose.values();for(int n=0;n<CHANNELS.length;n++)p.putFloat(CHANNELS[n],values[n]);result.add(p);});return result;
    }
    private static void readPoses(ListTag tags,java.util.Map<SkeletonDefinition,PuppetAnimation.Pose> poses) {
        for(int i=0;i<tags.size();i++){CompoundTag p=tags.getCompound(i);float[] values=PuppetAnimation.Pose.BIND.values();for(int n=0;n<CHANNELS.length;n++)values[n]=p.getFloat(CHANNELS[n]);poses.put(SkeletonDefinition.byId(p.getString("Bone")),PuppetAnimation.Pose.from(values));}
    }
    private PuppetNbt() {}
}
