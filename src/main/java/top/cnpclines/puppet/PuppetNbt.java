package top.cnpclines.puppet;

import java.util.*;
import com.google.gson.*;
import net.minecraft.nbt.*;
import org.apache.logging.log4j.LogManager;

/** Sole Lines protocol boundary. Native puppet fields and ordinary scripts are untouched. */
public final class PuppetNbt {
    public static final String ROOT="cnpclines:puppet";
    private static final String[] CHANNELS={"RX","RY","RZ","SX","SY","SZ","OX","OY","OZ","Bend","Twist","BendPosition","Distribution","PX","PY","PZ","SideBend"};
    public static NBTTagCompound write(PuppetState state){
        NBTTagCompound tag=new NBTTagCompound();tag.setInteger("SchemaVersion",4);tag.setBoolean("Enabled",state.enabled);tag.setInteger("Revision",state.revision);
        tag.setString("Name",state.clip.name());tag.setInteger("Duration",state.clip.duration());tag.setBoolean("Loop",state.clip.loop());tag.setBoolean("Hold",state.clip.hold());tag.setFloat("Speed",state.clip.speed());tag.setString("TimeUnit","game_tick_20");
        NBTTagList tracks=new NBTTagList();state.clip.tracks().forEach((bone,keys)->{NBTTagCompound track=new NBTTagCompound();track.setString("Bone",bone);track.setTag("Keys",writeKeys(keys));tracks.appendTag(track);});tag.setTag("Tracks",tracks);
        NBTTagList events=new NBTTagList();for(PuppetAnimation.ScriptEvent event:state.clip.events()){
            NBTTagCompound e=new NBTTagCompound();e.setString("EventId",event.id().toString());e.setInteger("Tick",event.tick());e.setBoolean("Enabled",event.enabled());e.setString("ScriptType","NPC");e.setString("Policy",event.policy().name());e.setString("Label",event.label());e.setString("Language",event.language());
            NBTTagList scripts=new NBTTagList();for(String source:event.scripts())scripts.appendTag(new NBTTagString(source));e.setTag("Scripts",scripts);events.appendTag(e);
        }tag.setTag("ScriptEvents",events);
        tag.setInteger("ProjectileAnchor",state.clip.projectileAnchor());tag.setInteger("MinAttackGap",state.clip.minAttackGap());tag.setInteger("MaxAttackGap",state.clip.maxAttackGap());
        NBTTagList markers=new NBTTagList();for(PuppetBehaviors.Marker marker:state.clip.markers()){NBTTagCompound m=new NBTTagCompound();m.setString("Id",marker.id().toString());m.setInteger("Tick",marker.tick());m.setInteger("Order",marker.order());m.setBoolean("Interruptible",marker.interruptible());markers.appendTag(m);}tag.setTag("AttackMarkers",markers);
        NBTTagList bindings=new NBTTagList();state.behaviors.bindings.forEach((slot,binding)->{
            NBTTagCompound b=new NBTTagCompound();b.setString("Slot",slot.name());PuppetState resource=new PuppetState();resource.clip=binding.clip();NBTTagCompound clip=write(resource);clip.removeTag("Bindings");clip.removeTag("Enabled");clip.removeTag("Revision");b.setTag("Clip",clip);
            b.setInteger("Priority",binding.priority());b.setBoolean("Interruptible",binding.interruptible());b.setBoolean("Repeat",binding.repeat());b.setInteger("Transition",binding.transition());b.setString("Mask",binding.mask().name());
            NBTTagList bones=new NBTTagList();binding.bones().stream().sorted().forEach(id->bones.appendTag(new NBTTagString(id)));b.setTag("Bones",bones);b.setFloat("Rate",binding.rate());b.setString("End",binding.end().name());b.setString("Next",binding.next().name());bindings.appendTag(b);
        });tag.setTag("Bindings",bindings);return tag;
    }
    private static NBTTagList writeKeys(List<PuppetAnimation.Key> source){
        NBTTagList keys=new NBTTagList();for(PuppetAnimation.Key key:source){
            NBTTagCompound k=new NBTTagCompound();k.setInteger("Tick",(int)Math.floor(key.tick()));if(key.tick()!=Math.floor(key.tick()))k.setDouble("SubTick",key.tick()-Math.floor(key.tick()));
            k.setString("Interpolation",key.interpolation().name());k.setString("CurveMode",key.curve().mode().name());
            if(key.curve().mode()==PuppetAnimation.CurveMode.EQUATION)k.setString("CurveEquation",key.curve().equation());
            if(key.curve().mode()==PuppetAnimation.CurveMode.VISUAL){k.setFloat("CurveX1",key.curve().x1());k.setFloat("CurveY1",key.curve().y1());k.setFloat("CurveX2",key.curve().x2());k.setFloat("CurveY2",key.curve().y2());}
            k.setInteger("Channels",key.channels());k.setBoolean("ShortestRotation",key.shortestRotation());float[] values=key.pose().values();for(int i=0;i<CHANNELS.length;i++)if(key.has(i))k.setFloat(CHANNELS[i],values[i]);keys.appendTag(k);
        }return keys;
    }
    /** Disk/network/resource values are checked once here; invalid data is never truncated. */
    public static PuppetState read(NBTTagCompound tag){
        if(tag==null||tag.getInteger("SchemaVersion")<1||tag.getInteger("SchemaVersion")>4)throw new IllegalArgumentException("Unsupported puppet schema");
        integers(tag,"SchemaVersion","Duration","Revision","ProjectileAnchor","MinAttackGap","MaxAttackGap");
        fields(tag,8,"Name","TimeUnit","Bone");fields(tag,99,"Speed","Enabled","Loop","Hold");
        int version=tag.getInteger("SchemaVersion"),duration=tag.getInteger("Duration");String name=tag.getString("Name");
        if(duration<1||duration>72000||name.trim().isEmpty()||name.length()>80)throw new IllegalArgumentException("Invalid clip name or duration");
        float speed=tag.hasKey("Speed")?tag.getFloat("Speed"):1;if(!Float.isFinite(speed)||speed<.05f||speed>20||tag.hasKey("TimeUnit")&&!tag.getString("TimeUnit").equals("game_tick_20"))throw new IllegalArgumentException("Invalid speed or time unit");
        Map<String,List<PuppetAnimation.Key>> tracks=new LinkedHashMap<>();
        if(version==1){if(!MeshDeformer.ARM.equals(tag.getString("Bone")))throw new IllegalArgumentException("Unsupported v1 bone");tracks.put(MeshDeformer.ARM,readKeys(tag,duration,13,version));}
        else{
            if(!tag.hasKey("Tracks",9))throw new IllegalArgumentException("Missing tracks");NBTTagList source=list(tag,"Tracks",10);
            if(source.tagCount()>SkeletonDefinition.values().length)throw new IllegalArgumentException("Too many tracks");int count=0;
            for(int n=0;n<source.tagCount();n++){NBTTagCompound track=source.getCompoundTagAt(n);String bone=track.getString("Bone");SkeletonDefinition.byId(bone);if(tracks.containsKey(bone))throw new IllegalArgumentException("Duplicate bone: "+bone);
                List<PuppetAnimation.Key> keys=readKeys(track,duration,CHANNELS.length,version);count+=keys.size();if(count>4096)throw new IllegalArgumentException("Too many total keys");tracks.put(bone,keys);}
        }
        List<PuppetAnimation.ScriptEvent> events=new ArrayList<>();Set<UUID> ids=new HashSet<>();int scriptSize=0;NBTTagList eventTags=list(tag,"ScriptEvents",10);
        if(eventTags.tagCount()>128)throw new IllegalArgumentException("Too many script events");
        for(int n=0;n<eventTags.tagCount();n++){
            NBTTagCompound e=eventTags.getCompoundTagAt(n);integers(e,"Tick");fields(e,8,"EventId","ScriptType","Policy","Label","Language");fields(e,99,"Enabled");UUID id=UUID.fromString(e.getString("EventId"));int time=e.getInteger("Tick");String label=e.getString("Label"),language=e.getString("Language");
            if(!ids.add(id)||time<0||time>duration||!e.getString("ScriptType").equals("NPC")||label.length()>80||language.trim().isEmpty()||language.length()>64)throw new IllegalArgumentException("Invalid NPC script event: "+id);
            NBTTagList tabs=list(e,"Scripts",8);if(tabs.tagCount()>40)throw new IllegalArgumentException("Too many script tabs");List<String> sources=new ArrayList<>();
            for(int tab=0;tab<tabs.tagCount();tab++){String source=tabs.getStringTagAt(tab);scriptSize+=source.length();sources.add(source);}if(scriptSize>262144)throw new IllegalArgumentException("Script source exceeds 262144 characters");
            events.add(new PuppetAnimation.ScriptEvent(id,time,e.getBoolean("Enabled"),PuppetAnimation.ExecutionPolicy.valueOf(e.getString("Policy")),label,language,sources));
        }
        int anchor=tag.getInteger("ProjectileAnchor"),min=tag.getInteger("MinAttackGap"),max=tag.hasKey("MaxAttackGap")?tag.getInteger("MaxAttackGap"):20;
        if(anchor<0||anchor>duration||min<0||max<Math.max(1,min)||max>72000)throw new IllegalArgumentException("Invalid behavior anchor/attack interval");
        List<PuppetBehaviors.Marker> markers=new ArrayList<>();Set<UUID> markerIds=new HashSet<>();Set<Integer> orders=new HashSet<>();NBTTagList markerTags=list(tag,"AttackMarkers",10);
        if(markerTags.tagCount()>64)throw new IllegalArgumentException("Too many attack markers");
        for(int n=0;n<markerTags.tagCount();n++){NBTTagCompound m=markerTags.getCompoundTagAt(n);integers(m,"Tick","Order");fields(m,99,"Interruptible");UUID id=UUID.fromString(m.getString("Id"));int time=m.getInteger("Tick"),order=m.getInteger("Order");if(!markerIds.add(id)||!orders.add(order)||time<0||time>duration||order<0||order>63)throw new IllegalArgumentException("Invalid attack marker");markers.add(new PuppetBehaviors.Marker(id,time,order,m.getBoolean("Interruptible")));}
        PuppetState state=new PuppetState();state.enabled=tag.getBoolean("Enabled");state.revision=Math.max(0,tag.getInteger("Revision"));
        state.clip=new PuppetAnimation.Clip(name,duration,tracks,tag.getBoolean("Loop"),tag.getBoolean("Hold"),speed,events,markers,anchor,min,max);
        NBTTagList bindings=list(tag,"Bindings",10);if(bindings.tagCount()>PuppetBehaviors.Slot.values().length)throw new IllegalArgumentException("Too many behavior bindings");
        for(int n=0;n<bindings.tagCount();n++){
            NBTTagCompound b=bindings.getCompoundTagAt(n),clip=b.getCompoundTag("Clip");integers(b,"Priority","Transition");fields(b,99,"Rate","Interruptible","Repeat");PuppetBehaviors.Slot slot=PuppetBehaviors.Slot.valueOf(b.getString("Slot"));
            if(clip.hasKey("Bindings"))throw new IllegalArgumentException("Nested NPC bindings are not clip resources");int priority=b.getInteger("Priority"),transition=b.getInteger("Transition");float rate=b.getFloat("Rate");
            if(state.behaviors.bindings.containsKey(slot)||priority<0||priority>1000||transition<0||transition>1200||!Float.isFinite(rate)||rate<.05f||rate>20)throw new IllegalArgumentException("Invalid behavior binding: "+slot);
            Set<String> bones=new HashSet<>();NBTTagList mask=list(b,"Bones",8);if(mask.tagCount()>SkeletonDefinition.values().length)throw new IllegalArgumentException("Too many mask bones");for(int i=0;i<mask.tagCount();i++){String id=mask.getStringTagAt(i);SkeletonDefinition.byId(id);bones.add(id);}
            state.behaviors.bindings.put(slot,new PuppetBehaviors.Binding(read(clip).clip,priority,b.getBoolean("Interruptible"),b.getBoolean("Repeat"),transition,PuppetBehaviors.Mask.valueOf(b.getString("Mask")),bones,rate,PuppetBehaviors.End.valueOf(b.getString("End")),PuppetBehaviors.Slot.valueOf(b.getString("Next"))));
        }return state;
    }
    private static List<PuppetAnimation.Key> readKeys(NBTTagCompound track,int duration,int channelCount,int version){
        if(!track.hasKey("Keys",9))throw new IllegalArgumentException("Missing keys");NBTTagList keys=list(track,"Keys",10);if(keys.tagCount()>512)throw new IllegalArgumentException("Too many keys");
        List<PuppetAnimation.Key> list=new ArrayList<>();double previous=-1;int used=0;
        for(int n=0;n<keys.tagCount();n++){
            NBTTagCompound k=keys.getCompoundTagAt(n);integers(k,"Tick","Channels");fields(k,99,"SubTick","ShortestRotation");double fraction=k.getDouble("SubTick"),tick=k.getInteger("Tick")+fraction;int channels=version<3?PuppetAnimation.ALL_CHANNELS:k.getInteger("Channels");
            if(channels<=0||(channels&~PuppetAnimation.ALL_CHANNELS)!=0)throw new IllegalArgumentException("Invalid channel mask");
            if(!Double.isFinite(fraction)||fraction<0||fraction>=1||tick<0||tick<previous||tick>duration||tick==previous&&(used&channels)!=0)throw new IllegalArgumentException("Invalid key order/overlap");
            used=tick==previous?used|channels:channels;previous=tick;float[] values=PuppetAnimation.Pose.BIND.values();
            for(int i=0;i<channelCount;i++){if((channels&(1<<i))==0)continue;if(!k.hasKey(CHANNELS[i],99))throw new IllegalArgumentException("Missing channel");values[i]=k.getFloat(CHANNELS[i]);if(!Float.isFinite(values[i])||Math.abs(values[i])>1000000)throw new IllegalArgumentException("Non-finite or overflowing transform");}
            if(values[11]<0||values[11]>1||values[12]<.01f||values[12]>1)throw new IllegalArgumentException("Invalid skin weight domain");
            PuppetAnimation.Interpolation interpolation=PuppetAnimation.Interpolation.valueOf(k.getString("Interpolation"));PuppetAnimation.Curve curve=PuppetAnimation.Curve.preset(interpolation);
            if(version>=4&&k.hasKey("CurveMode"))switch(PuppetAnimation.CurveMode.valueOf(k.getString("CurveMode"))){
                case PRESET:break;
                case EQUATION:curve=PuppetAnimation.Curve.equation(k.getString("CurveEquation"));break;
                case VISUAL:for(String field:new String[]{"CurveX1","CurveY1","CurveX2","CurveY2"})if(!k.hasKey(field,99))throw new IllegalArgumentException("Missing visual curve control point");curve=PuppetAnimation.Curve.visual(k.getFloat("CurveX1"),k.getFloat("CurveY1"),k.getFloat("CurveX2"),k.getFloat("CurveY2"));break;
            }
            list.add(new PuppetAnimation.Key(tick,PuppetAnimation.Pose.from(values),interpolation,channels,version>=3&&k.getBoolean("ShortestRotation"),curve));
        }return list;
    }
    private static void fields(NBTTagCompound tag,int type,String... names){for(String name:names)if(tag.hasKey(name)&&!tag.hasKey(name,type))throw new IllegalArgumentException("Invalid field type: "+name);}
    private static void integers(NBTTagCompound tag,String... names){for(String name:names)if(tag.hasKey(name)&&(!tag.hasKey(name,99)||!Double.isFinite(tag.getDouble(name))||tag.getDouble(name)!=tag.getInteger(name)))throw new IllegalArgumentException("Invalid integer: "+name);}
    private static NBTTagList list(NBTTagCompound tag,String name,int type){
        fields(tag,9,name);NBTTagList value=tag.getTagList(name,type);
        if(tag.hasKey(name)&&((NBTTagList)tag.getTag(name)).tagCount()>0&&((NBTTagList)tag.getTag(name)).getTagType()!=type)throw new IllegalArgumentException("Invalid list entries: "+name);
        return value;
    }
    public static String writeResource(PuppetAnimation.Clip clip,String model){PuppetState resource=new PuppetState();resource.clip=clip;NBTTagCompound tag=write(resource);tag.removeTag("Enabled");tag.removeTag("Revision");tag.removeTag("Bindings");tag.setString("ModelType",model);return new GsonBuilder().setPrettyPrinting().create().toJson(toJson(tag));}
    public static PuppetAnimation.Clip readResource(String json,String model){
        JsonElement parsed=new JsonParser().parse(json);if(!parsed.isJsonObject())throw new IllegalArgumentException("Expected an animation object");NBTTagCompound tag=(NBTTagCompound)fromJson(parsed);
        if(!model.equals(tag.getString("ModelType")))throw new IllegalArgumentException("Incompatible ModelType: "+tag.getString("ModelType"));return read(tag).clip;
    }
    // 1.12 has no NbtOps/JsonOps. This representation adapter contains no protocol validation.
    private static JsonElement toJson(NBTBase value){
        if(value instanceof NBTTagCompound){JsonObject object=new JsonObject();NBTTagCompound tag=(NBTTagCompound)value;for(String key:tag.getKeySet())object.add(key,toJson(tag.getTag(key)));return object;}
        if(value instanceof NBTTagList){JsonArray array=new JsonArray();NBTTagList list=(NBTTagList)value;for(int i=0;i<list.tagCount();i++)array.add(toJson(list.get(i)));return array;}
        if(value instanceof NBTTagString)return new JsonPrimitive(((NBTTagString)value).getString());
        if(value instanceof NBTPrimitive){NBTPrimitive number=(NBTPrimitive)value;return value.getId()<=4?new JsonPrimitive(number.getLong()):new JsonPrimitive(number.getDouble());}
        throw new IllegalArgumentException("Unsupported animation JSON value");
    }
    private static NBTBase fromJson(JsonElement value){
        if(value.isJsonObject()){NBTTagCompound tag=new NBTTagCompound();for(Map.Entry<String,JsonElement> entry:value.getAsJsonObject().entrySet())tag.setTag(entry.getKey(),fromJson(entry.getValue()));return tag;}
        if(value.isJsonArray()){NBTTagList tags=new NBTTagList();for(JsonElement element:value.getAsJsonArray()){NBTBase tag=fromJson(element);if(tags.tagCount()>0&&tags.getTagType()!=tag.getId())throw new IllegalArgumentException("Mixed animation JSON array");tags.appendTag(tag);}return tags;}
        if(value.isJsonPrimitive()){JsonPrimitive p=value.getAsJsonPrimitive();if(p.isString())return new NBTTagString(p.getAsString());if(p.isBoolean())return new NBTTagByte((byte)(p.getAsBoolean()?1:0));if(p.isNumber())return new NBTTagDouble(p.getAsDouble());}
        throw new IllegalArgumentException("Invalid animation JSON value");
    }
    public static void saveRoot(PuppetState state,NBTTagCompound root){root.setTag(ROOT,state.unreadable==null?write(state):state.unreadable.copy());}
    public static PuppetState loadRoot(NBTTagCompound root){
        if(!root.hasKey(ROOT))return new PuppetState();
        try{return read(root.getCompoundTag(ROOT));}catch(IllegalArgumentException ex){PuppetState state=new PuppetState();state.unreadable=root.getTag(ROOT).copy();LogManager.getLogger("CNPC Lines").warn("Puppet data preserved but disabled: {}",ex.getMessage());return state;}
    }
    public static void writeSpawn(PuppetState state,NBTTagCompound root){
        saveRoot(state,root);NBTTagCompound runtime=new NBTTagCompound();writePlayer(runtime,"",state.player);PuppetBehaviors behavior=state.behaviors;
        runtime.setBoolean("Manual",behavior.manual);runtime.setBoolean("Suspended",behavior.suspended);runtime.setBoolean("Interrupted",behavior.interrupted);runtime.setString("Base",behavior.baseSlot==null?"":behavior.baseSlot.name());runtime.setString("Overlay",behavior.overlay==null?"":behavior.overlay.name());
        writePlayer(runtime,"Base",behavior.base);runtime.setLong("BaseAge",Math.max(0,behavior.now-behavior.baseChanged));runtime.setLong("OverlayAge",Math.max(0,behavior.now-behavior.overlayChanged));runtime.setTag("BaseFrom",writePoses(behavior.baseFrom));runtime.setTag("OverlayFrom",writePoses(behavior.overlayFrom));
        runtime.setString("Notification",behavior.notification);runtime.setString("Debug",behavior.debug);runtime.setLong("EventTick",behavior.eventTick);if(behavior.lastMarker!=null)runtime.setUniqueId("LastMarker",behavior.lastMarker);
        root.setTag("cnpclines:puppet_runtime",runtime);root.setBoolean("cnpclines:puppet_storage_unavailable",state.storageUnavailable);
    }
    private static void writePlayer(NBTTagCompound tag,String prefix,PuppetAnimation.Player player){tag.setDouble(prefix+"Time",player.time);tag.setBoolean(prefix+"Playing",player.playing);tag.setBoolean(prefix+"Stopped",player.stopped);tag.setBoolean(prefix+"Finished",player.finished);tag.setUniqueId(prefix+"Instance",player.instance);tag.setLong(prefix+"LoopIndex",player.loopIndex);tag.setFloat(prefix+"Rate",player.rate);}
    private static void readPlayer(NBTTagCompound tag,String prefix,PuppetAnimation.Player player,long now){player.time=tag.getDouble(prefix+"Time");player.playing=tag.getBoolean(prefix+"Playing");player.stopped=tag.getBoolean(prefix+"Stopped");player.finished=tag.getBoolean(prefix+"Finished");if(tag.hasUniqueId(prefix+"Instance"))player.instance=tag.getUniqueId(prefix+"Instance");player.loopIndex=tag.getLong(prefix+"LoopIndex");player.rate=tag.hasKey(prefix+"Rate")?tag.getFloat(prefix+"Rate"):1;player.anchor=now;}
    public static PuppetState readSpawn(NBTTagCompound root,long now){
        PuppetState state=loadRoot(root);state.storageUnavailable=root.getBoolean("cnpclines:puppet_storage_unavailable");NBTTagCompound runtime=root.getCompoundTag("cnpclines:puppet_runtime");readPlayer(runtime,"",state.player,now);
        PuppetBehaviors b=state.behaviors;b.now=now;b.manual=runtime.getBoolean("Manual");b.suspended=runtime.getBoolean("Suspended");b.interrupted=runtime.getBoolean("Interrupted");
        if(!runtime.getString("Base").isEmpty())b.baseSlot=PuppetBehaviors.Slot.valueOf(runtime.getString("Base"));if(!runtime.getString("Overlay").isEmpty())b.overlay=PuppetBehaviors.Slot.valueOf(runtime.getString("Overlay"));readPlayer(runtime,"Base",b.base,now);
        b.baseChanged=now-runtime.getLong("BaseAge");b.overlayChanged=now-runtime.getLong("OverlayAge");readPoses(runtime.getTagList("BaseFrom",10),b.baseFrom);readPoses(runtime.getTagList("OverlayFrom",10),b.overlayFrom);
        b.notification=runtime.getString("Notification");b.debug=runtime.getString("Debug");b.eventTick=runtime.getLong("EventTick");if(runtime.hasUniqueId("LastMarker"))b.lastMarker=runtime.getUniqueId("LastMarker");state.player.stopped=!root.hasKey("cnpclines:puppet_runtime")||state.player.stopped;return state;
    }
    private static NBTTagList writePoses(Map<SkeletonDefinition,PuppetAnimation.Pose> poses){NBTTagList result=new NBTTagList();poses.forEach((bone,pose)->{NBTTagCompound p=new NBTTagCompound();p.setString("Bone",bone.id);float[] values=pose.values();for(int n=0;n<CHANNELS.length;n++)p.setFloat(CHANNELS[n],values[n]);result.appendTag(p);});return result;}
    private static void readPoses(NBTTagList tags,Map<SkeletonDefinition,PuppetAnimation.Pose> poses){for(int i=0;i<tags.tagCount();i++){NBTTagCompound p=tags.getCompoundTagAt(i);float[] values=PuppetAnimation.Pose.BIND.values();for(int n=0;n<CHANNELS.length;n++)values[n]=p.getFloat(CHANNELS[n]);poses.put(SkeletonDefinition.byId(p.getString("Bone")),PuppetAnimation.Pose.from(values));}}
    private PuppetNbt(){}
}
