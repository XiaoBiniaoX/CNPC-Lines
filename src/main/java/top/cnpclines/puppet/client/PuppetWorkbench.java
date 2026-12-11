package top.cnpclines.puppet.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import top.cnpclines.puppet.client.legacy.*;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.EnumHandSide;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.puppet.math.org.joml.Vector3f;
import top.cnpclines.puppet.math.org.joml.Vector4f;
import top.cnpclines.network.NetworkHandler;
import top.cnpclines.puppet.PuppetAnimation;
import top.cnpclines.puppet.PuppetAnimation.Clip;
import top.cnpclines.puppet.PuppetAnimation.Key;
import top.cnpclines.puppet.PuppetAnimation.Pose;
import top.cnpclines.puppet.PuppetNbt;
import top.cnpclines.puppet.PuppetPackets;
import top.cnpclines.puppet.PuppetState;
import top.cnpclines.puppet.PuppetBehaviors;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.SkeletonPose;
import top.cnpclines.puppet.client.PuppetKeyframes.KeyRef;

/** Local authoring workspace; world and preview share tracks, skeleton and cached native UV meshes. */
public final class PuppetWorkbench extends Screen {
    private static final int BG=0xFF222C33,PANEL=0xFF303D46,TEXT=0xFFE5EBEF,AMBER=0xFFE5B766,CYAN=0xFF73CBD1;
    private static final int[] AXES={0xFFE57575,0xFF83BD86,0xFF80A9E3};
    private static final String[] CHANNELS={"rx","ry","rz","sx","sy","sz","ox","oy","oz","bend","twist","position","distribution","px","py","pz","side_bend"};
    private static final String[] GROUPS={"group_general","group_projectile","group_melee","group_movement","group_sprint","group_standing"};
    private static final EntityEquipmentSlot[] EQUIPMENT_SLOTS=EntityEquipmentSlot.values();
    public final EntityCustomNpc npc;
    private final GuiScreen returnTo;
    private Clip clip=PuppetAnimation.example();
    private Pose pose=Pose.BIND;
    private final PuppetAnimation.Player clock=new PuppetAnimation.Player();
    private boolean enabled,loaded,dirty,refreshing,selected=true,scrubbing,panning,orbiting,orbitCandidate,autoKey=true,poseEdited,dragChanged;
    private int revision,left,right,timeline,dragAxis=-1,dragButton=-1;
    private double tick,orbitStartX,orbitStartY;
    private float uiScale=1,yaw=18,pitch=-8,zoom=1,dragAngle,dragDelta,dragSign=1;
    private float[] dragCenter,dragU,dragV;
    private Pose dragPose;
    private SkeletonDefinition clickBone;
    private double transformX,transformY;
    private final Vector3f viewTarget=new Vector3f();
    private Vector3f viewSelection;
    private top.cnpclines.puppet.math.org.joml.Matrix4f previewInverse;
    private int previewScale;
    private SkeletonDefinition bone=SkeletonDefinition.RIGHT_ARM;
    private int treeScroll,mode;
    private int equipment;
    private boolean showEmptyAttachments;
    private int activeChannel,divider,trackScroll;
    private double keyDragTick,keyDragDelta;
    private float leftRatio=.19f,rightRatio=.255f,timelineRatio=.40f;
    private double viewStart,pixelsPerTick;
    private double selectionX,selectionY,selectionEndX,selectionEndY;
    private boolean selecting,dragKeys,timePanning,shortestRotation=false,pendingTrackPress,keyMenu;
    private long trackPressAt;
    private double pendingTrackX,pendingTrackY,contextTick;
    private int keyMenuX,keyMenuY;
    private Clip keyDragClip;
    private KeyRef lastKeyClick;
    private long keyClickAt;
    private PuppetAnimation.Interpolation interpolation=PuppetAnimation.Interpolation.LINEAR;
    private PuppetAnimation.Curve curve=PuppetAnimation.Curve.preset(PuppetAnimation.Interpolation.LINEAR);
    private String curveEquationText="t";
    private final EnumSet<SkeletonDefinition> collapsed=EnumSet.allOf(SkeletonDefinition.class),hidden=EnumSet.noneOf(SkeletonDefinition.class),locked=EnumSet.noneOf(SkeletonDefinition.class),expandedTracks=EnumSet.noneOf(SkeletonDefinition.class),openTrackNodes=EnumSet.noneOf(SkeletonDefinition.class),selection=EnumSet.of(SkeletonDefinition.RIGHT_ARM);
    private final java.util.EnumMap<SkeletonDefinition,Pose> drafts=new java.util.EnumMap<>(SkeletonDefinition.class);
    private static final class EditState {
        final Clip clip,baseClip;final java.util.Map<PuppetBehaviors.Slot,PuppetBehaviors.Binding> bindings;final java.util.Map<SkeletonDefinition,Pose> drafts;final SkeletonDefinition bone;final PuppetBehaviors.Slot slot;final double tick;final EnumSet<SkeletonDefinition> selection;final int channel;final String action;
        EditState(Clip clip,Clip baseClip,java.util.Map<PuppetBehaviors.Slot,PuppetBehaviors.Binding> bindings,java.util.Map<SkeletonDefinition,Pose> drafts,SkeletonDefinition bone,PuppetBehaviors.Slot slot,double tick,EnumSet<SkeletonDefinition> selection,int channel,String action){this.clip=clip;this.baseClip=baseClip;this.bindings=bindings;this.drafts=drafts;this.bone=bone;this.slot=slot;this.tick=tick;this.selection=selection;this.channel=channel;this.action=action;}
    }
    private static final class Track {final SkeletonDefinition bone;final int channel;Track(SkeletonDefinition bone,int channel){this.bone=bone;this.channel=channel;}}
    private final PuppetKeyframes keyframes=new PuppetKeyframes();
    private final Set<KeyRef> selectedKeys=keyframes.selected;
    private String status="loading";
    private final List<EditBox> fields=new ArrayList<>();
    private EditBox name,search,timeInput,durationInput,liveField,curveEquationField;
    private final List<Integer> fieldChannels=new ArrayList<>();
    private int inspectorSection,sectionTop=148,scopeHintY;
    private final int[] sectionY=new int[4];
    private boolean snap=true,includeChildren,recordFullPose,worldTesting;
    private Component treeTip;
    private long dialClick;
    private int lastDial=-1;
    private float focusX,focusY;
    private String searchText="";
    private int behaviorGroup;
    private PuppetBehaviors.Slot editSlot;
    private Clip baseClip=clip;
    private boolean eventMenu,interpolationMenu,historyMenu;
    private int menuX,menuY,historyScroll;
    private final ArrayDeque<EditState> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private final PuppetPicking picking=new PuppetPicking();
    private final List<List<float[]>> rings=new ArrayList<>();
    private final List<float[]> axisHandles=new ArrayList<>();
    private final List<float[]> axisSteps=new ArrayList<>();
    private float[] shoulder,hinge,sideHinge;
    private java.util.UUID selectedEvent;
    private EditBox eventTime,eventLabel;
    private boolean dragEvent;
    private int eventOriginalTick;
    private long eventClick;
    private PuppetAnimation.ScriptEvent copiedEvent;
    private final java.util.EnumMap<PuppetBehaviors.Slot,PuppetBehaviors.Binding> bindings=new java.util.EnumMap<>(PuppetBehaviors.Slot.class);

    public PuppetWorkbench(GuiScreen parent,EntityCustomNpc npc) {
        super(tr("title"));returnTo=parent;this.npc=npc;viewTarget.set(0,npc.height/2,0);collapsed.remove(SkeletonDefinition.ROOT);collapsed.remove(SkeletonDefinition.TORSO);
    }
    private static Component tr(String key,Object... args) { return Component.translatable("cnpclines.puppet."+key,args); }
    @Override protected void init() {
        // Keep text and targets readable on maximized windows, independently of Minecraft's GUI scale.
        int actualWidth=actualWidth(),actualHeight=actualHeight();
        uiScale=Math.min(actualWidth/1000f,actualHeight/620f);
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        left=Math.max(148,Math.min(240,(int)(width*leftRatio)));
        right=width-Math.max(244,Math.min(width/3,(int)(width*rightRatio)));
        timeline=Math.max(210,height-Math.max(210,Math.min((int)(height*.70f),(int)(height*timelineRatio))));
        if(pixelsPerTick==0)pixelsPerTick=Math.max(2,(right-left-28)/(double)clip.duration());
        button(8,6,40,"back",this::onClose);
        button(52,6,48,"save",()->send(PuppetPackets.SAVE));
        button(104,6,82,"resources",()->{if(commitEdits())mc.displayGuiScreen(new PuppetResourceScreen(this,clip,bone));});
        button(190,6,40,"undo",()->history(false));button(234,6,40,"redo",()->history(true));
        name=new EditBox(font,282,6,142,18,tr("animation_name"));name.setMaxLength(80);name.setValue(clip.name());name.setTooltip(tr("animation_name"));
        name.setResponder(value->{if(!refreshing&&!value.trim().isEmpty()&&!value.equals(clip.name()))change(new Clip(value,clip.duration(),clip.tracks(),clip.loop(),clip.hold(),clip.speed(),clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap()));});
        addRenderableWidget(name);
        button(440,6,135,enabled?"backend_skeleton":"backend_native",()->send(PuppetPackets.SAVE,!enabled));
        button(585,6,100,"safe_preview",this::preview);
        button(689,6,46,"preview_pause",()->clock.playing=false);
        button(739,6,58,"preview_stop",()->{clock.stop();scrub(0);});
        button(width-170,6,162,"world_test",()->{
            if(!commitEdits())return;
            mc.displayGuiScreen(new ConfirmScreen(yes->{mc.displayGuiScreen(this);if(yes){worldTesting=true;send(PuppetPackets.PLAY);}},tr("world_test"),tr("world_test_detail")));
        });
        search=new EditBox(font,8,64,left-40,18,tr("bone_search"));search.setMaxLength(64);search.setHint(tr("bone_search"));search.setValue(searchText);
        search.setResponder(value->{searchText=value;treeScroll=0;});addRenderableWidget(search);
        equipment=equipmentState();
        addRenderableWidget(Button.builder(Component.literal(showEmptyAttachments?"−":"+"),b->{showEmptyAttachments=!showEmptyAttachments;rebuildWidgets();})
            .bounds(left-26,64,18,18).tooltip(tr(showEmptyAttachments?"hide_empty_attachments":"show_empty_attachments")).build());
        button(8,timeline-24,left-16,"new_clip",()->{if(!commitEdits())return;replaceClip(new Clip(tr("untitled").getString(),30,java.util.Collections.emptyMap(),false,true));select(SkeletonDefinition.RIGHT_ARM);scrub(0);});
        fields.clear();fieldChannels.clear();eventTime=null;eventLabel=null;curveEquationField=null;
        if(event()!=null) {
            PuppetAnimation.ScriptEvent event=event();
            eventTime=new EditBox(font,right+84,68,width-right-92,18,tr("event_time"));eventTime.setMaxLength(5);eventTime.setValue(Integer.toString(event.tick()));addRenderableWidget(eventTime);
            eventLabel=new EditBox(font,right+84,92,width-right-92,18,tr("event_label"));eventLabel.setMaxLength(80);eventLabel.setValue(event.label());addRenderableWidget(eventLabel);
            button(right+8,116,width-right-16,"apply_event",()->{if(commitEvent())rebuildWidgets();});
            button(right+8,140,width-right-16,"edit_script",this::editScript);
            button(right+8,164,width-right-16,event.enabled()?"event_enabled":"event_disabled",()->{
                PuppetAnimation.ScriptEvent current=event();change(clip.event(new PuppetAnimation.ScriptEvent(current.id(),current.tick(),!current.enabled(),current.policy(),current.label(),current.language(),current.scripts())));rebuildWidgets();
            });
            button(right+8,188,width-right-16,event.policy()==PuppetAnimation.ExecutionPolicy.LOOP?"policy_loop":"policy_instance",()->{
                PuppetAnimation.ScriptEvent current=event();change(clip.event(new PuppetAnimation.ScriptEvent(current.id(),current.tick(),current.enabled(),current.policy()==PuppetAnimation.ExecutionPolicy.LOOP?PuppetAnimation.ExecutionPolicy.INSTANCE:PuppetAnimation.ExecutionPolicy.LOOP,current.label(),current.language(),current.scripts())));rebuildWidgets();
            });
            button(right+8,212,(width-right-20)/2,"copy_event",()->copiedEvent=event());
            button(right+12+(width-right-20)/2,212,(width-right-20)/2,"delete_event",this::deleteEvent);
        } else {
        sectionTop=dialChannels().length>3?218:148;
        int y=sectionTop;
        String[] sections={"transform_section","deformation_section","attachment_section","animation_section"};
        for(int section=0;section<4;section++) {
            sectionY[section]=-1;
            if(section==0&&bone.attachment()||section==1&&deformationChannels(bone).length==0||section==2&&!bone.attachment())continue;
            int target=section;sectionY[section]=y;
            control(right+8,y,width-right-16,Component.literal(inspectorSection==section?"▾ ":"▸ ").append(tr(sections[section])),()->{if(commitFields()){inspectorSection=inspectorSection==target?-1:target;rebuildWidgets();}});y+=22;
            if(inspectorSection!=section)continue;
            if(section==0||section==2) {
                for(int base:new int[]{0,3,13,6}) {
                    int cell=(width-right-24)/3;
                    for(int axis=0;axis<3;axis++)addField(base+axis,right+12+axis*cell+10,y+12,cell-14);
                    y+=36;
                }
                button(right+8,y,width-right-16,"reset_pose_only",()->reset(PuppetAnimation.ALL_CHANNELS));y+=24;
            } else if(section==1) {
                for(int channel:deformationChannels(bone)){addField(channel,right+136,y,width-right-144);y+=24;}
                button(right+8,y,width-right-16,"reset_deformation",()->{int mask=0;for(int c:deformationChannels(bone))mask|=1<<c;reset(mask);});y+=24;
            } else {
                button(right+8,y,width-right-16,"edit_transition",this::editCurve);y+=22;
                button(right+8,y,width-right-16,clip.loop()?"loop":"once",()->{change(new Clip(clip.name(),clip.duration(),clip.tracks(),!clip.loop(),clip.hold(),clip.speed(),clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap()));rebuildWidgets();});y+=22;
                button(right+8,y,width-right-16,clip.hold()?"hold":"restore",()->{change(new Clip(clip.name(),clip.duration(),clip.tracks(),clip.loop(),!clip.hold(),clip.speed(),clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap()));rebuildWidgets();});y+=22;
                button(right+8,y,width-right-16,"mirror_tracks",this::mirrorTracks);y+=24;
            }
        }
        button(right+8,y+4,width-right-16,includeChildren?"pose_targets_descendants":"pose_targets_selected",()->{includeChildren=!includeChildren;rebuildWidgets();});
        scopeHintY=y+26;
        }
        for(int n=0;n<3;n++){int next=n;button(left+8+n*58,62,54,new String[]{"rotate","scale","offset"}[n],()->{if(!commitFields())return;mode=next;activeChannel=next*3;inspectorSection=bone.attachment()?2:0;rebuildWidgets();});}
        button(left+186,62,48,"fit_view",this::fitView);
        button(left+238,62,48,"focus_view",this::focusSelection);
        addRenderableWidget(CycleButton.<String>builder(v->tr("view_"+v)).withValues("front","side","back","top","perspective").withInitialValue("perspective").displayOnlyValue().create(right-92,62,84,18,tr("view"),(c,v)->{yaw=v.equals("side")?90:v.equals("back")?180:v.equals("perspective")?18:0;pitch=v.equals("top")?-89:v.equals("perspective")?-8:0;}));
        int[] groups={0,5,1,2,3,4};int groupWidth=Math.min(94,(right-188)/groups.length);
        for(int n=0;n<groups.length;n++){int group=groups[n];button(8+n*groupWidth,timeline+6,groupWidth-4,GROUPS[group],()->switchGroup(group));}
        button(8+groups.length*groupWidth,timeline+6,112,"group_settings",()->{if(commitEdits())mc.displayGuiScreen(new PuppetBehaviorScreen(this,clip,bindings,editSlot));});
        literalButton(right-60,timeline+6,24,"−",()->{timelineRatio=Math.max(.25f,timelineRatio-.1f);rebuildWidgets();});
        literalButton(right-32,timeline+6,24,"+",()->{timelineRatio=Math.min(.70f,timelineRatio+.1f);rebuildWidgets();});
        if(editSlot!=null){Button slots=addRenderableWidget(CycleButton.<PuppetBehaviors.Slot>builder(v->tr("slot_"+v.name().toLowerCase(Locale.ROOT))).withValues(groupSlots(behaviorGroup)).withInitialValue(editSlot).displayOnlyValue().create(8,timeline+30,left-16,18,tr("behavior_slot"),(c,v)->switchSlot(v)));if(editSlot==PuppetBehaviors.Slot.IDLE)slots.setTooltip(tr("standing_help"));}
        float toolScale=Math.min(1,(right-left-16)/490f);int toolLeft=left+8;
        timeInput=timeField(toolLeft,timeline+30,(int)(50*toolScale),number(tick),false);
        durationInput=timeField(toolLeft+(int)(56*toolScale),timeline+30,(int)(50*toolScale),Integer.toString(clip.duration()),true);
        literalButton(toolLeft+(int)(112*toolScale),timeline+30,(int)(24*toolScale),"−1",()->scrub(tick-1));literalButton(toolLeft+(int)(140*toolScale),timeline+30,(int)(24*toolScale),"+1",()->scrub(tick+1));
        button(toolLeft+(int)(168*toolScale),timeline+30,(int)(48*toolScale),"prev_key",()->navigate(false,false));button(toolLeft+(int)(220*toolScale),timeline+30,(int)(48*toolScale),"next_key",()->navigate(true,false));
        button(toolLeft+(int)(272*toolScale),timeline+30,(int)(48*toolScale),"prev_event",()->navigate(false,true));button(toolLeft+(int)(324*toolScale),timeline+30,(int)(48*toolScale),"next_event",()->navigate(true,true));
        button(toolLeft+(int)(376*toolScale),timeline+30,(int)(62*toolScale),snap?"snap_on":"snap_off",()->{snap=!snap;rebuildWidgets();});
        literalButton(toolLeft+(int)(442*toolScale),timeline+30,(int)(22*toolScale),"−",()->pixelsPerTick=Math.max(.25,pixelsPerTick/1.25));literalButton(toolLeft+(int)(468*toolScale),timeline+30,(int)(22*toolScale),"+",()->pixelsPerTick=Math.min(160,pixelsPerTick*1.25));
        button(8,timeline+54,left-16,autoKey?"auto_on":"auto_off",()->{if(commitFields()){autoKey=!autoKey;rebuildWidgets();}});
        int toolWidth=(right-left-24)/5;
        button(toolLeft,timeline+54,toolWidth,"record_key",()->record(recordFullPose?PuppetAnimation.ALL_CHANNELS:1<<activeChannel));
        addRenderableWidget(CycleButton.<Boolean>builder(value->tr(value?"key_pose":"key_channel")).withValues(false,true).withInitialValue(recordFullPose).displayOnlyValue().create(toolLeft+toolWidth+4,timeline+54,toolWidth,18,tr("record_scope"),(c,value)->recordFullPose=value));
        button(toolLeft+2*(toolWidth+4),timeline+54,toolWidth,"delete_key",this::deleteKeys);
        button(toolLeft+3*(toolWidth+4),timeline+54,toolWidth,"add_script_at_time",()->{if(!commitFields())return;PuppetAnimation.ScriptEvent event=new PuppetAnimation.ScriptEvent(java.util.UUID.randomUUID(),(int)Math.round(tick),true,PuppetAnimation.ExecutionPolicy.LOOP,"","ECMAScript",java.util.Arrays.asList("function timeline(event) {\n    // event.npc, event.tick, event.loopIndex\n}\n"));change(clip.event(event));selectedEvent=event.id();selectedKeys.clear();selected=false;editScript();});
        button(toolLeft+4*(toolWidth+4),timeline+54,toolWidth,"edit_transition",this::editCurve);
        if(worldTesting){button(8,34,106,"world_pause",()->send(PuppetPackets.PAUSE));button(118,34,106,"world_stop",()->{send(PuppetPackets.STOP);worldTesting=false;rebuildWidgets();});}
        button(right+8,height-78,width-right-16,"history",()->{historyMenu=true;historyScroll=0;menuX=right+8;menuY=height-262;});
        if(!loaded) send(PuppetPackets.READ);
    }
    private static String number(double value) { return String.format(Locale.ROOT,"%.3f",value).replaceAll("0+$","").replaceAll("\\.$",""); }
    private void addField(int channel,int x,int y,int w) {
        EditBox field=new EditBox(font,x,y,w,18,tr(CHANNELS[channel])) {
            @Override public boolean mouseClicked(double mx,double my,int button) {boolean hit=super.mouseClicked(mx,my,button);if(hit)activeChannel=channel;return hit;}
            @Override public boolean keyPressed(int key,int scan,int modifiers) {
                if(key==257||key==335){if(commitField(this,channel))PuppetWorkbench.this.setFocused(null);return true;}
                if(key==256){if(liveField==this){liveField=null;history(false);}else setValue(fieldNumber(channel));PuppetWorkbench.this.setFocused(null);status="ready";return true;}
                if(key==258){if(!commitField(this,channel))return true;int index=fields.indexOf(this),next=Math.floorMod(index+(hasShiftDown()?-1:1),fields.size());setFocused(false);PuppetWorkbench.this.setFocused(fields.get(next));fields.get(next).setFocused(true);activeChannel=fieldChannels.get(next);return true;}
                return super.keyPressed(key,scan,modifiers);
            }
        };
        field.setMaxLength(14);field.setValue(fieldNumber(channel));field.setTooltip(tr(channel>=13&&channel<=15?"bone_position_help":channel>=6&&channel<=8?"detach_help":CHANNELS[channel]));
        field.setResponder(value->{
            if(refreshing)return;activeChannel=channel;status="input_pending";
            if(!field.isFocused()||clock.playing||locked(bone))return;
            try {
                float next=Float.parseFloat(value);
                if(!Float.isFinite(next)||Math.abs(next)>1_000_000||channel==11&&(next<0||next>1)||channel==12&&(next<.01f||next>1))return;
                if(next!=pose.value(channel)){if(liveField!=field){remember();liveField=field;}applyPose(pose.with(channel,next),1<<channel);}
            }catch(NumberFormatException ignored) { /* Incomplete numbers such as '-' stay editable until Enter. */ }
        });
        fields.add(field);fieldChannels.add(channel);addRenderableWidget(field);
    }
    private String fieldNumber(int channel){return channel>=3&&channel<=5?String.format(Locale.ROOT,"%.2f",pose.value(channel)):number(pose.value(channel));}
    private EditBox timeField(int x,int y,int w,String value,boolean duration) {
        EditBox input=new EditBox(font,x,y,w,18,tr(duration?"duration_input":"time_input")) {
            @Override public boolean keyPressed(int key,int scan,int modifiers) {
                if(key!=257&&key!=335)return super.keyPressed(key,scan,modifiers);
                if(commitTime(this,duration))PuppetWorkbench.this.setFocused(null);
                return true;
            }
        };input.setMaxLength(12);input.setValue(value);input.setTooltip(tr(duration?"duration_input":"time_input"));addRenderableWidget(input);return input;
    }
    private boolean commitTime(EditBox input,boolean duration) {
        double time;
        try {time=Double.parseDouble(input.getValue());}catch(NumberFormatException ex){status="invalid";return false;}
        double last=clip.tracks().values().stream().flatMap(List::stream).mapToDouble(Key::tick).max().orElse(0);
        if(!drafts.isEmpty())last=Math.max(last,tick);
        last=Math.max(last,Math.max(clip.projectileAnchor(),Math.max(clip.events().stream().mapToInt(PuppetAnimation.ScriptEvent::tick).max().orElse(0),clip.markers().stream().mapToInt(PuppetBehaviors.Marker::tick).max().orElse(0))));
        if(!Double.isFinite(time)||time<0||time>72000||duration&&(time!=Math.floor(time)||time<Math.max(1,last))){status="invalid";return false;}
        if(duration){flushDrafts();change(new Clip(clip.name(),(int)time,clip.tracks(),clip.loop(),clip.hold(),clip.speed(),clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap()));tick=Math.min(tick,time);pose=clip.evaluate(bone.id,tick);refreshFields();}
        else {scrub(time);input.setValue(number(tick));}
        return true;
    }
    private static int[] deformationChannels(SkeletonDefinition node) {
        switch(node) {
            case TORSO:return new int[]{9,10,16,11,12};
            case RIGHT_ARM:case LEFT_ARM:case RIGHT_LEG:case LEFT_LEG:return new int[]{9,10,11,12};
            case WAIST:return new int[]{9,10};case WAIST_SIDE:return new int[]{16};
            case RIGHT_ELBOW:case LEFT_ELBOW:case RIGHT_KNEE:case LEFT_KNEE:return new int[]{9,10};
            default:return new int[0];
        }
    }
    private int[] dialChannels() {
        int base=mode*3;
        if(mode!=0||deformationChannels(bone).length==0)return new int[]{base,base+1,base+2};
        if(bone==SkeletonDefinition.TORSO)return new int[]{0,1,2,9,16};
        return new int[]{0,1,2,bone==SkeletonDefinition.WAIST_SIDE?16:9};
    }
    private static String nodeType(SkeletonDefinition node) {
        if(node==SkeletonDefinition.MAINHAND||node==SkeletonDefinition.OFFHAND)return "type_item";
        if(node.attachment())return "type_equipment";
        if(node==SkeletonDefinition.HAT)return "type_skin";
        switch(node){case WAIST:case WAIST_SIDE:case RIGHT_ELBOW:case LEFT_ELBOW:case RIGHT_KNEE:case LEFT_KNEE:case RIGHT_HAND:case LEFT_HAND:case RIGHT_FOOT:case LEFT_FOOT:return "type_joint";default:return "type_bone";}
    }
    private List<SkeletonDefinition> editTargets() {
        EnumSet<SkeletonDefinition> targets=EnumSet.copyOf(selection);
        if(includeChildren){for(SkeletonDefinition node:SkeletonDefinition.values())for(SkeletonDefinition p=parent(node);p!=null;p=parent(p))if(selection.contains(p)){targets.add(node);break;}}
        else {for(SkeletonDefinition node:selection)for(SkeletonDefinition p=parent(node);p!=null;p=parent(p))if(selection.contains(p)){targets.remove(node);break;}}
        return targets.stream().filter(n->!locked(n)).collect(java.util.stream.Collectors.toList());
    }
    private boolean locked(SkeletonDefinition node){for(SkeletonDefinition p=node;p!=null;p=parent(p))if(locked.contains(p))return true;return false;}
    private void applyPose(Pose next,int channels) {
        Pose before=pose;
        for(SkeletonDefinition node:editTargets()) {
            Pose value=drafts.getOrDefault(node,clip.evaluate(node.id,tick));
            for(int c=0;c<17;c++)if((channels&(1<<c))!=0)value=value.with(c,value.value(c)+next.value(c)-before.value(c));
            drafts.put(node,value);
        }
        pose=drafts.getOrDefault(bone,clip.evaluate(bone.id,tick));poseEdited=!drafts.isEmpty();clock.playing=false;
    }
    private void preview() {
        if(!commitEdits())return;
        if(tick>=clip.duration())scrub(0);clock.time=tick;clock.play(0);
    }
    private PuppetBehaviors.Slot[] groupSlots(int group) {
        switch(group){case 1:return new PuppetBehaviors.Slot[]{PuppetBehaviors.Slot.PROJECTILE};case 2:return new PuppetBehaviors.Slot[]{PuppetBehaviors.Slot.MELEE};case 3:return new PuppetBehaviors.Slot[]{PuppetBehaviors.Slot.WALK,PuppetBehaviors.Slot.JUMP,PuppetBehaviors.Slot.LANDING};case 5:return new PuppetBehaviors.Slot[]{PuppetBehaviors.Slot.IDLE};default:return new PuppetBehaviors.Slot[]{PuppetBehaviors.Slot.SPRINT_START,PuppetBehaviors.Slot.SPRINT_LOOP,PuppetBehaviors.Slot.SPRINT_JUMP,PuppetBehaviors.Slot.SPRINT_LANDING,PuppetBehaviors.Slot.SPRINT_STOP};}
    }
    private void switchGroup(int group) {
        switchSlot(group==0?null:groupSlots(group)[0]);
    }
    private void switchSlot(PuppetBehaviors.Slot slot) {
        if(!commitEdits())return;
        editSlot=slot;behaviorGroup=groupFor(slot);
        clip=slot==null?baseClip:bindings.containsKey(slot)?bindings.get(slot).clip():new Clip(tr("slot_"+slot.name().toLowerCase(Locale.ROOT)).getString(),30,java.util.Collections.emptyMap(),!slot.attack(),true);
        selectedKeys.clear();selectedEvent=null;viewStart=0;pixelsPerTick=0;trackScroll=0;scrub(0);rebuildWidgets();
    }
    private void syncGroup() {
        if(editSlot==null){baseClip=clip;return;}
        PuppetBehaviors.Binding old=bindings.getOrDefault(editSlot,PuppetBehaviors.defaults(editSlot,clip));
        bindings.put(editSlot,new PuppetBehaviors.Binding(clip,old.priority(),old.interruptible(),old.repeat(),old.transition(),old.mask(),old.bones(),old.rate(),old.end(),old.next()));
    }
    private void navigate(boolean forward,boolean events) {
        java.util.TreeSet<Double> times=new java.util.TreeSet<Double>();
        if(events){clip.events().forEach(e->times.add((double)e.tick()));if(behaviorGroup==1)times.add((double)clip.projectileAnchor());if(behaviorGroup==2)clip.markers().forEach(m->times.add((double)m.tick()));}
        else clip.tracks().forEach((id,keys)->{if(selection.contains(SkeletonDefinition.byId(id)))keys.forEach(k->times.add(k.tick()));});
        Double next=forward?times.higher(tick):times.lower(tick);if(next!=null)scrub(next);
    }
    private void setViewTarget(Vector3f point) {
        Vector3f offset=new top.cnpclines.puppet.math.org.joml.Quaternionf().rotateZ((float)Math.PI).rotateX(SkeletonPose.rad(pitch)).rotateY(-SkeletonPose.rad(yaw)).transform(new Vector3f(point).sub(viewTarget)).mul(previewScale);
        focusX+=offset.x;focusY+=offset.y;viewTarget.set(point);
    }
    private void fitView(){yaw=18;pitch=-8;zoom=1;focusX=focusY=0;viewTarget.set(0,npc.height/2,0);}
    private int previewSize(){return Math.max(12,(int)(Math.min((right-left-40)/2.0,(timeline-174)/Math.max(2,npc.height))*zoom));}
    private void focusSelection(){if(shoulder==null||viewSelection==null)return;setViewTarget(viewSelection);focusX+=(left+right)/2f-shoulder[0];focusY+=(88+timeline-28)/2f-shoulder[1];}
    private void mirrorTracks() {
        if(!commitEdits())return;Clip next=clip;
        for(SkeletonDefinition source:selection) {
            String id=source.id.contains("right")?source.id.replace("right","left"):source.id.contains("left")?source.id.replace("left","right"):source.id;
            for(Key key:clip.keys(source.id)) {Pose p=key.pose();for(int c:new int[]{1,2,6,13,16})p=p.with(c,-p.value(c));next=next.key(id,new Key(key.tick(),p,key.interpolation(),key.channels(),key.shortestRotation(),key.curve()));}
        }
        change(next);status="track_copied";refreshFields();
    }
    private List<SkeletonDefinition> treeNodes() {
        List<SkeletonDefinition> nodes=new ArrayList<SkeletonDefinition>();
        appendTree(nodes,null);
        return searchText.trim().isEmpty()?nodes:nodes.stream().filter(n->tr(n.id).getString().toLowerCase(Locale.ROOT).contains(searchText.toLowerCase(Locale.ROOT))||n.id.contains(searchText.toLowerCase(Locale.ROOT))).collect(java.util.stream.Collectors.toList());
    }
    private void appendTree(List<SkeletonDefinition> nodes,SkeletonDefinition parent) {
        for(SkeletonDefinition node:SkeletonDefinition.values()) {
            if(parent(node)!=parent)continue;
            if(node.attachment()&&!showEmptyAttachments) {
                EntityEquipmentSlot slot;
                switch(node) {
                    case HELMET:slot=EntityEquipmentSlot.HEAD;break;case CHESTPLATE:slot=EntityEquipmentSlot.CHEST;break;
                    case LEGGINGS_WAIST:case RIGHT_LEGGINGS:case LEFT_LEGGINGS:slot=EntityEquipmentSlot.LEGS;break;
                    case RIGHT_BOOTS:case LEFT_BOOTS:slot=EntityEquipmentSlot.FEET;break;
                    case MAINHAND:slot=EntityEquipmentSlot.MAINHAND;break;case OFFHAND:slot=EntityEquipmentSlot.OFFHAND;break;
                    default:throw new IllegalStateException(node.id);
                }
                if((equipment&(1<<slot.ordinal()))==0)continue;
            }
            nodes.add(node);
            if(!collapsed.contains(node)||!searchText.trim().isEmpty())appendTree(nodes,node);
        }
    }
    private int equipmentState() {
        int result=(npc.getPrimaryHand()==EnumHandSide.LEFT)?1<<EQUIPMENT_SLOTS.length:0;
        for(EntityEquipmentSlot slot:EQUIPMENT_SLOTS)if(!npc.getItemStackFromSlot(slot).isEmpty())result|=1<<slot.ordinal();
        return result;
    }
    private void select(SkeletonDefinition next) {
        choose(next,false);
    }
    private void choose(SkeletonDefinition next,boolean additive) {
        selectedEvent=null;
        if(!additive)selection.clear();
        if(additive&&selection.contains(next)&&selection.size()>1)selection.remove(next);else selection.add(next);
        bone=selection.contains(next)?next:selection.iterator().next();selected=true;
        for(SkeletonDefinition parent=parent(next);parent!=null;parent=parent(parent))collapsed.remove(parent);
        int index=treeNodes().indexOf(next),rows=Math.max(1,(timeline-120)/18);
        if(index>=0&&index<treeScroll)treeScroll=index;else if(index>=treeScroll+rows)treeScroll=index-rows+1;
        pose=drafts.getOrDefault(bone,clip.evaluate(bone.id,tick));poseEdited=!drafts.isEmpty();
        inspectorSection=bone.attachment()?2:deformationChannels(bone).length>0&&nodeType(bone).equals("type_joint")?1:0;
        rebuildWidgets();
    }
    private SkeletonDefinition parent(SkeletonDefinition node) {
        return node.parent(npc.getPrimaryHand()==EnumHandSide.LEFT);
    }
    public boolean hidden(SkeletonDefinition node) {
        for(SkeletonDefinition parent=node;parent!=null;parent=parent(parent))if(hidden.contains(parent))return true;
        return false;
    }
    private void button(int x,int y,int w,String label,Runnable action) {
        control(x,y,w,tr(label),action);
    }
    private void literalButton(int x,int y,int w,String label,Runnable action) {control(x,y,w,Component.literal(label),action);}
    private void control(int x,int y,int w,Component text,Runnable action) {
        if(y+20>height-16||w<16||x+w>width-4)return;
        Button control=new Button(Button.builder(text,b->action.run()).bounds(x,y,w,18)) {
            @Override public void renderWidget(GuiGraphics graphics,int mx,int my,float partial) {
                boolean chosen=selected&&text.equals(tr(bone.id))||text.equals(tr(new String[]{"rotate","scale","offset"}[mode]))||text.equals(tr(GROUPS[behaviorGroup]))||autoKey&&text.equals(tr("auto_on"));
                int fill=chosen?0xFF395C65:isHoveredOrFocused()?0xFF4A5B66:0xFF374650;
                graphics.fill(getX(),getY(),getX()+getWidth(),getY()+getHeight(),fill);
                graphics.fill(getX(),getY()+getHeight()-1,getX()+getWidth(),getY()+getHeight(),chosen?CYAN:0xFF50616C);
                if(isFocused())graphics.renderOutline(getX(),getY(),getWidth(),getHeight(),CYAN);
                renderString(graphics,font,active?TEXT:0xFF84929C);
            }
            @Override public void renderString(GuiGraphics graphics,Font font,int color) {
                Component shown=font.width(getMessage())<=getWidth()-8?getMessage():
                    Component.literal(font.plainSubstrByWidth(getMessage().getString(),getWidth()-14)+"…");
                graphics.drawCenteredString(font,shown,getX()+getWidth()/2,getY()+(getHeight()-8)/2,color);
            }
        };
        Component help=text.equals(tr("auto_on"))||text.equals(tr("auto_off"))?tr("timeline_selection_help"):
            text.equals(tr("group_general"))?tr("manual_help"):
            text.equals(tr("backend_skeleton"))||text.equals(tr("backend_native"))?tr("backend_help"):
            text.equals(tr("save"))?tr("save_help"):text.equals(tr("group_standing"))?tr("standing_help"):text;
        control.setTooltip(help);
        addRenderableWidget(control);
    }
    private EditState editState(String action){return new EditState(clip,baseClip,new java.util.EnumMap<>(bindings),new java.util.EnumMap<>(drafts),bone,editSlot,tick,EnumSet.copyOf(selection),activeChannel,action);}
    private void remember(){remember("edit_pose");}
    private void remember(String action) {undo.push(editState(action));if(undo.size()>100)undo.removeLast();redo.clear();}
    private void change(Clip next) {if(clip.equals(next))return;remember("edit_animation");clip=next;syncGroup();dirty=true;}
    void replaceClip(Clip next) {change(next);selectedKeys.clear();drafts.clear();poseEdited=false;scrub(Math.min(tick,next.duration()));status="ready";}
    void replaceBindings(java.util.Map<PuppetBehaviors.Slot,PuppetBehaviors.Binding> next) {remember();bindings.clear();bindings.putAll(next);dirty=true;}
    void replaceBinding(PuppetBehaviors.Slot slot,PuppetBehaviors.Binding binding){remember();bindings.put(slot,binding);if(editSlot==slot){clip=binding.clip();pose=clip.evaluate(bone.id,tick);}dirty=true;}
    private static int groupFor(PuppetBehaviors.Slot slot){return slot==null?0:slot==PuppetBehaviors.Slot.IDLE?5:slot==PuppetBehaviors.Slot.PROJECTILE?1:slot==PuppetBehaviors.Slot.MELEE?2:slot.sprint()?4:3;}
    void editBehavior(PuppetBehaviors.Slot slot){switchSlot(slot);}
    private void history(boolean forward) {
        ArrayDeque<EditState> from=forward?redo:undo;ArrayDeque<EditState> to=forward?undo:redo;
        if(from.isEmpty())return;EditState previous=from.pop();to.push(editState(previous.action));
        clip=previous.clip;baseClip=previous.baseClip;bindings.clear();bindings.putAll(previous.bindings);drafts.clear();drafts.putAll(previous.drafts);bone=previous.bone;tick=previous.tick;editSlot=previous.slot;behaviorGroup=groupFor(editSlot);selection.clear();selection.addAll(previous.selection);activeChannel=previous.channel;pose=drafts.getOrDefault(bone,clip.evaluate(bone.id,tick));poseEdited=!drafts.isEmpty();
        dirty=true;clock.playing=false;liveField=null;selectedKeys.clear();rebuildWidgets();
    }
    private boolean commitField(EditBox field,int channel) {
        if(field.getValue().equals(fieldNumber(channel))&&liveField!=field)return true;
        float value;
        try {value=Float.parseFloat(field.getValue());}catch(NumberFormatException ex){status="invalid";return false;}
        if(!Float.isFinite(value)||Math.abs(value)>1_000_000||channel==11&&(value<0||value>1)||channel==12&&(value<.01f||value>1)){status="invalid";return false;}
        if(locked(bone)){status="locked_hint";refreshFields();return false;}
        if(pose.value(channel)!=value){remember();applyPose(pose.with(channel,value),1<<channel);}
        if(autoKey)storePose(1<<channel);liveField=null;
        activeChannel=channel;refreshFields();status="pose_hint";return true;
    }
    private boolean commitFields() {
        if(timeInput!=null&&timeInput.isFocused())return commitTime(timeInput,false);
        if(durationInput!=null&&durationInput.isFocused())return commitTime(durationInput,true);
        if(curveEquationField!=null&&curveEquationField.isFocused())return commitCurveEquation();
        if(event()!=null)return commitEvent();
        // Only the focused field can have uncommitted input; other values are formatted views.
        for(int n=0;n<fields.size();n++)if(fields.get(n).isFocused())return commitField(fields.get(n),fieldChannels.get(n));
        return true;
    }
    private boolean commitEdits() {
        if(!commitFields())return false;
        flushDrafts();return true;
    }
    /** Leaving a time/clip or saving records only authored differences, including unselected drafts. */
    private void flushDrafts() {
        if(drafts.isEmpty())return;
        Clip next=clip;
        for(java.util.Map.Entry<SkeletonDefinition,Pose> entry:drafts.entrySet()) {
            Pose before=clip.evaluate(entry.getKey().id,tick),value=entry.getValue();int channels=0;
            for(int c=0;c<17;c++)if(before.value(c)!=value.value(c))channels|=1<<c;
            if(channels!=0)next=recordPose(next,entry.getKey().id,value,channels);
        }
        if(!clip.equals(next)){change(next);status="draft_recorded";}
        drafts.clear();poseEdited=false;liveField=null;pose=clip.evaluate(bone.id,tick);
    }
    private PuppetAnimation.ScriptEvent event() {
        return clip.events().stream().filter(e->e.id().equals(selectedEvent)).findFirst().orElse(null);
    }
    private boolean commitEvent() {
        PuppetAnimation.ScriptEvent event=event();if(event==null||eventTime==null)return true;
        int time;try{time=Integer.parseInt(eventTime.getValue());}catch(NumberFormatException ex){status="invalid";return false;}
        if(time<0||time>clip.duration()){status="invalid";return false;}
        change(clip.event(new PuppetAnimation.ScriptEvent(event.id(),time,event.enabled(),event.policy(),eventLabel.getValue(),event.language(),event.scripts())));return true;
    }
    private void editScript() {
        if(!commitEvent())return;
        mc.displayGuiScreen(new PuppetScriptScreen(this,npc,event(),edited->{change(clip.event(edited));}));
    }
    private void deleteEvent() {if(event()!=null){change(clip.removeEvent(selectedEvent));selectedEvent=null;rebuildWidgets();}}
    private void reset(int channels) {
        if(locked(bone)){status="locked_hint";return;}remember("reset_pose_only");
        for(SkeletonDefinition node:editTargets()){Pose p=drafts.getOrDefault(node,clip.evaluate(node.id,tick));for(int n=0;n<17;n++)if((channels&(1<<n))!=0)p=p.with(n,Pose.BIND.value(n));drafts.put(node,p);}
        pose=drafts.getOrDefault(bone,pose);poseEdited=!drafts.isEmpty();clock.playing=false;if(autoKey)storePose(channels);status="reset_pose_help";refreshFields();
    }
    private void key() {record(1<<activeChannel);}
    private void record(int channels) {
        if(!commitFields())return;if(locked(bone)){status="locked_hint";return;}remember("record_key");storePose(channels);status="key_added";
    }
    private void storePose(int channels) {
        for(SkeletonDefinition node:editTargets()){
            Pose value=drafts.getOrDefault(node,clip.evaluate(node.id,tick));clip=recordPose(clip,node.id,value,channels);
            if(value.equals(clip.evaluate(node.id,tick)))drafts.remove(node);
        }
        dirty=true;syncGroup();poseEdited=!drafts.isEmpty();clock.stopped=false;
    }
    /** Existing channels keep their own outgoing curve and arc choice; only new channels use defaults. */
    private Clip recordPose(Clip target,String id,Pose value,int channels) {
        for(Key old:target.keys(id))if(old.tick()==tick) {
            int retained=channels&old.channels();
            if(retained!=0) {
                target=target.key(id,new Key(tick,value,old.interpolation(),retained,old.shortestRotation(),old.curve()));
                channels&=~retained;
            }
        }
        return channels==0?target:target.key(id,new Key(tick,value,PuppetAnimation.Interpolation.LINEAR,channels,false));
    }
    private void deleteKeys() {
        if(!commitEdits())return;
        Clip next=clip;
        if(selectedKeys.isEmpty()){for(SkeletonDefinition target:editTargets())next=next.remove(target.id,tick,1<<activeChannel);}
        else for(KeyRef key:selectedKeys)if(!locked(SkeletonDefinition.byId(key.bone)))next=next.remove(key.bone,key.tick,1<<key.channel);
        change(next);selectedKeys.clear();scrub(tick);
    }
    private void setSelectedInterpolation() {
        if(!commitEdits())return;
        curve=PuppetAnimation.Curve.preset(interpolation);setSelectedCurve();
    }
    private void setSelectedShortestRotation() {
        if(!commitEdits())return;Clip next=clip;
        for(KeyRef ref:selectedKeys)if(!locked(SkeletonDefinition.byId(ref.bone)))for(Key key:clip.keys(ref.bone,ref.channel))if(key.tick()==ref.tick)
            next=next.key(ref.bone,new Key(key.tick(),key.pose(),key.interpolation(),1<<ref.channel,shortestRotation,key.curve()));
        change(next);
    }
    private List<KeyRef> curveTargets() {
        List<KeyRef> targets=new ArrayList<KeyRef>();
        for(KeyRef ref:selectedKeys) {
            List<Key> keys=clip.keys(ref.bone,ref.channel);
            for(int n=0;n+1<keys.size();n++)if(keys.get(n).tick()==ref.tick){targets.add(ref);break;}
        }
        return targets;
    }
    private void editCurve() {
        if(!commitEdits())return;
        if(selectedKeys.isEmpty()){status="curve_select_key";return;}
        List<KeyRef> targets=new ArrayList<KeyRef>();
        for(KeyRef ref:curveTargets())if(!locked(SkeletonDefinition.byId(ref.bone)))targets.add(ref);
        if(targets.isEmpty()){status="curve_no_transition";return;}
        KeyRef first=targets.get(0);List<Key> keys=clip.keys(first.bone,first.channel);Key key=null,next=null;
        for(Key value:keys)if(value.tick()==first.tick){key=value;break;}
        for(Key value:keys)if(value.tick()>first.tick){next=value;break;}
        if(key==null||next==null){status="curve_no_transition";return;}
        Component context=tr("curve_segment",tr(first.bone),tr(CHANNELS[first.channel]),number(first.tick),number(next.tick()));
        boolean mixed=false;
        for(KeyRef ref:targets)for(Key value:clip.keys(ref.bone,ref.channel))if(value.tick()==ref.tick&&!value.curve().equals(key.curve()))mixed=true;
        Component scope=tr(mixed?"curve_scope_mixed":"curve_scope",targets.size(),selectedKeys.size()-targets.size());
        clock.playing=false;
        mc.displayGuiScreen(new PuppetCurveScreen(this,key.curve(),key.shortestRotation(),context,scope,this::applyCurve));
    }
    private void applyCurve(PuppetAnimation.Curve edited,Boolean shortArc) {
        Clip next=clip;
        for(KeyRef ref:curveTargets())if(!locked(SkeletonDefinition.byId(ref.bone)))for(Key key:clip.keys(ref.bone,ref.channel))if(key.tick()==ref.tick)
            next=next.key(ref.bone,new Key(key.tick(),key.pose(),key.interpolation(),1<<ref.channel,shortArc==null?key.shortestRotation():shortArc.booleanValue(),edited));
        change(next);focusKeySelection();loadCurveSelection();pose=clip.evaluate(bone.id,tick);status="curve_applied";rebuildWidgets();
    }
    private void focusKeySelection() {
        if(!selectedKeys.isEmpty()){selectedEvent=null;selected=true;inspectorSection=3;}
    }
    private void setCurveMode(PuppetAnimation.CurveMode mode) {
        if(!commitEdits())return;
        switch(mode) {
            case PRESET:curve=PuppetAnimation.Curve.preset(interpolation);break;
            case EQUATION:curve=PuppetAnimation.Curve.equation(curveEquationText);break;
            case VISUAL:curve=curve.mode()==PuppetAnimation.CurveMode.VISUAL?curve:PuppetAnimation.Curve.visual(.42f,0,.58f,1);break;
        }
        setSelectedCurve();rebuildWidgets();
    }
    private boolean commitCurveEquation() {
        String source=curveEquationField==null?curveEquationText:curveEquationField.getValue();
        PuppetAnimation.Curve next;
        try {next=PuppetAnimation.Curve.equation(source);}catch(IllegalArgumentException ex){status="curve_invalid";return false;}
        if(curveEquationField!=null)curveEquationField.setFocused(false);setFocused(null);
        flushDrafts();curveEquationText=source;curve=next;
        setSelectedCurve();status="curve_applied";rebuildWidgets();return true;
    }
    private void editVisualCurve() {
        editCurve();
    }
    private void setSelectedCurve() {
        Clip next=clip;
        for(KeyRef ref:selectedKeys)if(!locked(SkeletonDefinition.byId(ref.bone)))for(Key key:clip.keys(ref.bone,ref.channel))if(key.tick()==ref.tick)
            next=next.key(ref.bone,new Key(key.tick(),key.pose(),curve.mode()==PuppetAnimation.CurveMode.PRESET?curve.preset():key.interpolation(),1<<ref.channel,key.shortestRotation(),curve));
        change(next);pose=clip.evaluate(bone.id,tick);refreshFields();
    }
    private void loadCurveSelection() {
        for(KeyRef ref:selectedKeys)for(Key key:clip.keys(ref.bone,ref.channel))if(key.tick()==ref.tick) {
            selectedEvent=null;selected=true;
            inspectorSection=3;
            curve=key.curve();interpolation=key.interpolation();shortestRotation=key.shortestRotation();
            if(curve.mode()==PuppetAnimation.CurveMode.EQUATION)curveEquationText=curve.equation();
            return;
        }
    }
    private List<Track> tracks() {
        ArrayList<Track> rows=new ArrayList<Track>();
        for(SkeletonDefinition node:new SkeletonDefinition[]{SkeletonDefinition.TORSO,SkeletonDefinition.HEAD,SkeletonDefinition.RIGHT_ARM,SkeletonDefinition.LEFT_ARM,SkeletonDefinition.RIGHT_LEG,SkeletonDefinition.LEFT_LEG})appendTracks(rows,node);
        return rows;
    }
    private void appendTracks(List<Track> rows,SkeletonDefinition node) {
        rows.add(new Track(node,-1));
        if(expandedTracks.contains(node))for(int c=0;c<17;c++){int channel=c;if(c<9||c>=13&&c<=15||java.util.Arrays.stream(deformationChannels(node)).anyMatch(value->value==channel))rows.add(new Track(node,c));}
        if(openTrackNodes.contains(node))for(SkeletonDefinition child:SkeletonDefinition.values())if(parent(child)==node&&child!=SkeletonDefinition.HEAD&&child!=SkeletonDefinition.RIGHT_ARM&&child!=SkeletonDefinition.LEFT_ARM&&child!=SkeletonDefinition.RIGHT_LEG&&child!=SkeletonDefinition.LEFT_LEG)appendTracks(rows,child);
    }
    private double timeX(double time) {return left+12+(time-viewStart)*pixelsPerTick;}
    private double timeAt(double x) {double time=viewStart+(x-left-12)/pixelsPerTick;return snap?Math.round(time):Math.round(time*1000)/1000.;}
    private List<KeyRef> rowKeys(Track row) {
        LinkedHashSet<KeyRef> refs=new LinkedHashSet<KeyRef>();
        for(Key key:clip.keys(row.bone.id))for(int channel=0;channel<17;channel++)
            if((row.channel<0||row.channel==channel)&&key.has(channel))refs.add(new KeyRef(row.bone.id,key.tick(),channel));
        return new ArrayList<>(refs);
    }
    /** Select only the nearest time column; a wide row must not silently select several segments. */
    private List<KeyRef> hitKeys(Track row,double x) {
        List<KeyRef> refs=rowKeys(row);KeyRef nearest=null;double distance=Double.POSITIVE_INFINITY;
        for(KeyRef ref:refs){double candidate=Math.abs(timeX(ref.tick)-x);if(candidate<distance){distance=candidate;nearest=ref;}}
        if(nearest==null||distance>=7)return new ArrayList<KeyRef>();
        List<KeyRef> hits=new ArrayList<KeyRef>();for(KeyRef ref:refs)if(ref.tick==nearest.tick)hits.add(ref);return hits;
    }
    private void copyKeys() {
        if(!commitEdits())return;
        if(selectedKeys.isEmpty())return;
        keyframes.copy(clip);
        status="copied";
    }
    private void pasteKeys() {pasteKeys(tick);}
    private void pasteKeys(double at) {
        if(!keyframes.hasClipboard())return;
        if(!commitEdits())return;
        Clip next;try{next=keyframes.paste(clip,bone.id,at,id->locked(SkeletonDefinition.byId(id)));}catch(IllegalArgumentException ex){status="invalid";return;}
        change(next);scrub(at);loadCurveSelection();rebuildWidgets();
    }
    private void moveKeys() {
        if(keyDragDelta==0)return;
        Clip next=keyframes.move(keyDragClip,keyDragDelta,id->locked(SkeletonDefinition.byId(id)));
        change(next);scrub(tick);
    }
    private void send(int operation) {
        send(operation,operation==PuppetPackets.SAVE);
    }
    private void send(int operation,boolean activate) {
        if(operation!=PuppetPackets.READ&&!loaded)return;
        if((operation==PuppetPackets.SAVE||operation==PuppetPackets.PLAY)&&!commitEdits())return;
        // Apply enables the saved animations; the explicit toggle may also save them disabled.
        if(operation==PuppetPackets.SAVE){enabled=activate;dirty=true;}
        PuppetState draft=new PuppetState();draft.enabled=enabled;draft.clip=editSlot==null?clip:baseClip;draft.revision=revision;draft.behaviors.bindings.putAll(bindings);
        // NBT协议集中在PuppetNbt；存储引用只由服务端持久化边界处理。
        NetworkHandler.INSTANCE.sendToServer(new PuppetPackets.Edit(npc.getEntityId(),operation,revision,PuppetNbt.write(draft)));
        status=operation==PuppetPackets.SAVE?"saving":"loading";
        if(operation==PuppetPackets.SAVE)rebuildWidgets();
    }
    public void receive(PuppetPackets.Snapshot packet) {
        if(!packet.error().isEmpty()){status=packet.error();return;}
        PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();
        revision=state.revision;
        if(!loaded||packet.saved()) {
            baseClip=state.clip;bindings.clear();bindings.putAll(state.behaviors.bindings);clip=editSlot==null?baseClip:bindings.getOrDefault(editSlot,PuppetBehaviors.defaults(editSlot,new Clip(tr("untitled").getString(),30,java.util.Collections.emptyMap(),false,true))).clip();enabled=state.enabled;loaded=true;dirty=false;drafts.clear();poseEdited=false;pose=clip.evaluate(bone.id,tick);rebuildWidgets();
        }
        status=packet.saved()?(!enabled?"saved_disabled":editSlot==null?"saved_manual":"saved"):"ready";
        if(state.unreadable!=null)status="corrupt";
        if(state.storageUnavailable)status="storage";
    }
    @Override public void tick() {
        if(equipment!=equipmentState()&&!(getFocused() instanceof EditBox))rebuildWidgets();
        fields.forEach(EditBox::tick);if(name!=null)name.tick();if(search!=null)search.tick();if(timeInput!=null)timeInput.tick();if(durationInput!=null)durationInput.tick();
        if(eventTime!=null){eventTime.tick();eventLabel.tick();}
        if(curveEquationField!=null)curveEquationField.tick();
        if(pendingTrackPress&&Minecraft.getSystemTime()-trackPressAt>=250){pendingTrackPress=false;selecting=true;}
        if(clock.playing) {
            clock.update(clock.anchor+1,clip);tick=clock.time;pose=clock.pose(0,clip,bone.id);refreshFields();
        }
    }
    private void refreshFields() {
        refreshing=true;
        for(int i=0;i<fields.size();i++) fields.get(i).setValue(fieldNumber(fieldChannels.get(i)));
        if(timeInput!=null&&!timeInput.isFocused())timeInput.setValue(number(tick));
        refreshing=false;
    }
    private void scrub(double t) {
        flushDrafts();
        tick=Math.max(0,Math.min(clip.duration(),t));clock.playing=false;clock.time=tick;clock.stopped=false;
        pose=clip.evaluate(bone.id,tick);poseEdited=false;refreshFields();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int mouseX=mx,mouseY=my;
        // GuiGraphics otherwise flushes every fill, including every segment of a dial or ring.
        g.drawManaged(()->renderWorkspace(g,mouseX,mouseY,partial));
    }
    private void renderWorkspace(GuiGraphics g,int mx,int my,float partial) {
        mx=(int)(mx/uiScale);my=(int)(my/uiScale);
        g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,BG);g.fill(0,32,left,timeline,PANEL);g.fill(right,32,width,height-18,PANEL);
        g.fill(0,timeline,right,height-18,0xFF263139);g.fill(0,0,width,30,0xFF18232A);
        g.drawString(font,tr("hierarchy").copy().withStyle(net.minecraft.util.text.TextFormatting.BOLD),8,43,TEXT,false);
        g.drawString(font,tr(event()!=null?"script_track":bone.id).copy().withStyle(net.minecraft.util.text.TextFormatting.BOLD),right+8,40,CYAN,false);
        g.drawString(font,tr("viewport"),left+8,43,TEXT,false);
        g.drawString(font,tr("animation_name_label"),282,30,0xFF9FAFB9,false);
        g.drawString(font,font.plainSubstrByWidth(tr(worldTesting?"world_test_active":clock.playing?"safe_preview_active":"preview_edit").getString(),right-left-110),left+82,43,worldTesting?AXES[0]:CYAN,false);
        if(dirty||poseEdited)g.drawString(font,"*",429,11,AMBER,false);
        renderTree(g,mx,my);
        if(event()==null) {
            int cell=(width-right-16)/3;
            g.drawString(font,tr(nodeType(bone)),right+8,58,0xFF9FAFB9,false);
            int[] channels=dialChannels();
            for(int n=0;n<channels.length;n++) {
                int channel=channels[n],cx=right+8+n%3*cell+cell/2,cy=111+n/3*70;
                int color=n<3?AXES[n]:channel==16?CYAN:AMBER;
                String label=n<3?String.valueOf((char)('X'+n)):tr(CHANNELS[channel]).getString();
                g.drawCenteredString(font,font.plainSubstrByWidth(label,cell-4),cx,cy-33,color);
                dial(g,cx,cy,22,pose.value(channel),color,fieldNumber(channel),activeChannel==channel);
            }
            for(int n=0;n<fields.size();n++) {
                int channel=fieldChannels.get(n);EditBox input=fields.get(n);
                if(channel<9||channel>=13&&channel<=15) {
                    int axis=channel<9?channel%3:channel-13;
                    if(axis==0)g.drawString(font,tr(channel==0?"rotation_group":channel==3?"scale_multiplier":channel==6?"detach_group":"bone_position_group"),right+12,input.getY()-11,channel/3==mode?CYAN:TEXT,false);
                    g.drawString(font,String.valueOf((char)('X'+axis)),input.getX()-10,input.getY()+5,AXES[axis],false);
                } else g.drawString(font,tr(channel==9?(bone==SkeletonDefinition.TORSO||bone==SkeletonDefinition.WAIST?"waist_bend":bone==SkeletonDefinition.RIGHT_LEG||bone==SkeletonDefinition.LEFT_LEG||bone==SkeletonDefinition.RIGHT_KNEE||bone==SkeletonDefinition.LEFT_KNEE?"knee_bend":"elbow_bend"):CHANNELS[channel]),right+12,input.getY()+5,TEXT,false);
                input.setEditable(!clock.playing&&!locked(bone));
            }
            g.drawString(font,tr("selection_count",selection.size()),right+8,height-52,CYAN,false);
            g.drawString(font,tr("history_count",undo.size(),redo.size()),right+8,height-38,TEXT,false);
            List<String> scopeHint=font.split(tr("parent_motion_help"),width-right-16);
            for(int n=0;n<scopeHint.size();n++)g.drawString(font,scopeHint.get(n),right+8,scopeHintY+n*9,0xFF9FAFB9,false);
        }
        if(event()!=null) {g.drawString(font,tr("event_time"),right+8,73,TEXT,false);g.drawString(font,tr("event_label"),right+8,97,TEXT,false);}
        clip(g,left+2,88,right-2,timeline-28);
        int floor=timeline-70;
        for(int x=left+8;x<right;x+=24)line(g,new float[]{(left+right)/2f,floor-42},new float[]{x,floor},0xFF303F48);
        for(int y=floor-36;y<=floor;y+=12)g.fill(left+8,y,right-8,y+1,0xFF303F48);
        picking.clear();rings.clear();axisHandles.clear();axisSteps.clear();shoulder=null;hinge=null;sideHinge=null;viewSelection=null;
        if(PuppetPackets.supported(npc)) {
            PuppetClient.preview=npc;PuppetClient.viewport=this;
            double time=clock.playing?clock.sampleTime(partial,clip):tick;
            PuppetClient.previewSkeleton=new SkeletonPose(node->drafts.getOrDefault(node,clock.stopped?Pose.BIND:clip.evaluate(node.id,time)),npc instanceof noppes.npcs.entity.EntityNpcAlex,npc.getPrimaryHand()==EnumHandSide.LEFT);
            int showName=npc.display.getShowName(),orientation=npc.ais.orientation;boolean updateClient=npc.updateClient;
            float bodyYaw=npc.renderYawOffset,previousBodyYaw=npc.prevRenderYawOffset,entityYaw=npc.rotationYaw,entityPitch=npc.rotationPitch,headYaw=npc.rotationYawHead,previousHeadYaw=npc.prevRotationYawHead;
            try {
                npc.display.setShowName(1);
                // Rotate the whole preview; the inventory follow-angle helper turns the head separately.
                npc.ais.orientation=180;npc.renderYawOffset=npc.prevRenderYawOffset=180;npc.rotationYaw=180;npc.rotationPitch=0;npc.rotationYawHead=npc.prevRotationYawHead=180;
                int scale=previewSize();previewScale=scale;
                top.cnpclines.puppet.math.org.joml.Quaternionf view=new top.cnpclines.puppet.math.org.joml.Quaternionf().rotateX(SkeletonPose.rad(pitch)).rotateY(-SkeletonPose.rad(yaw));
                top.cnpclines.puppet.math.org.joml.Quaternionf rotation=new top.cnpclines.puppet.math.org.joml.Quaternionf().rotateZ((float)Math.PI).mul(view);
                Vector3f offset=rotation.transform(new Vector3f(viewTarget)).mul(scale);
                float previewX=(left+right)/2f+focusX-offset.x,previewY=timeline-72-scale*npc.height/2+focusY-offset.y;
                previewInverse=new top.cnpclines.puppet.math.org.joml.Matrix4f(g.pose().last().pose()).translate(previewX,previewY,50).scale(scale,scale,-scale).rotate(rotation).invert();
                g.pose().pushPose();
                try {g.pose().translate(previewX,previewY,0);PuppetPreview.render(scale,rotation,npc);}
                finally {g.pose().popPose();}
            } finally {
                npc.ais.orientation=orientation;npc.renderYawOffset=bodyYaw;npc.prevRenderYawOffset=previousBodyYaw;npc.rotationYaw=entityYaw;npc.rotationPitch=entityPitch;npc.rotationYawHead=headYaw;npc.prevRotationYawHead=previousHeadYaw;
                npc.display.setShowName(showName);npc.updateClient=updateClient;
                PuppetClient.preview=null;PuppetClient.previewSkeleton=null;PuppetClient.viewport=null;
            }
        } else g.drawString(font,tr("model"),left+8,60,AMBER,false);
        // InventoryScreen flushes the entity at Z=50. Controls must be drawn in front of its depth.
        g.pose().pushPose();g.pose().translate(0,0,300);
        if(selected)picking.outline(g,selection,CYAN);
        int hovered=selected?hitGizmo(mx,my):-1;
        if(selected) {
            for(int axis=0;axis<rings.size();axis++) {
                List<float[]> ring=rings.get(axis);
                int color=dragAxis==mode*3+axis||dragAxis<0&&hovered==mode*3+axis?TEXT:AXES[axis];
                for(int i=1;i<ring.size();i++) {
                    float[] a=ring.get(i-1);float[] b=ring.get(i);boolean front=mode!=0||(a[2]+b[2])/2<=shoulder[2];
                    if(front||i%2==0)line(g,a,b,front?color:(color&0xFFFFFF)|0x55000000,front?2:1);
                }
                float[] label=axisHandles.get(axis);
                g.fill((int)label[0]-7,(int)label[1]-7,(int)label[0]+8,(int)label[1]+8,0xFF18232A);
                g.renderOutline((int)label[0]-7,(int)label[1]-7,15,15,color);
                g.drawCenteredString(font,String.valueOf((char)('X'+axis)),(int)label[0],(int)label[1]-4,color);
                if(mode!=0){float[] tip=ring.get(ring.size()-1);if(mode==1)g.renderOutline((int)tip[0]-4,(int)tip[1]-4,9,9,color);else{float[] base=ring.get(0);double angle=Math.atan2(tip[1]-base[1],tip[0]-base[0]);for(int sign:new int[]{-1,1})line(g,tip,new float[]{tip[0]-(float)Math.cos(angle+sign*.5)*9,tip[1]-(float)Math.sin(angle+sign*.5)*9},color,2);}}
            }
            if(hinge!=null)dial(g,(int)hinge[0],(int)hinge[1],12,pose.bend(),AMBER,"",dragAxis==9||hovered==9);
            if(sideHinge!=null)dial(g,(int)sideHinge[0],(int)sideHinge[1],12,pose.sideBend(),CYAN,"",dragAxis==16||hovered==16);
        }
        g.flush();g.pose().popPose();
        g.disableScissor();
        g.drawString(font,font.plainSubstrByWidth(tr("viewport_navigation").getString(),right-left-16),left+8,timeline-25,TEXT,false);
        g.drawString(font,font.plainSubstrByWidth(tr("current_mode").append(tr(new String[]{"rotate","scale","offset"}[mode])).append(" · ").append(tr(bone.id)).getString(),right-left-16),left+8,timeline-13,CYAN,false);
        renderTimeline(g);
        g.fill(left-1,32,left+1,timeline,0xFF50616C);g.fill(right-1,32,right+1,height-18,0xFF50616C);
        g.fill(0,timeline-2,right,timeline,0xFF50616C);
        g.fill(0,height-18,width,height,0xFF18232A);
        g.drawString(font,font.plainSubstrByWidth(tr(dragAxis>=0?"gizmo_help":status).getString()+(dirty?" *":""),width-16),8,height-12,AMBER,false);
        super.render(g,mx,my,partial);
        if(treeTip!=null)g.renderTooltip(font,treeTip,mx,my);
        if(eventMenu){g.fill(menuX-2,menuY-2,menuX+144,menuY+82,0xFF18232A);String[] actions={"copy_event","move_event","toggle_event","delete_event"};for(int n=0;n<actions.length;n++)g.drawString(font,tr(actions[n]),menuX+6,menuY+5+n*20,TEXT,false);}
         if(interpolationMenu){g.fill(menuX-2,menuY-2,width-8,menuY+PuppetAnimation.Interpolation.values().length*20+2,0xFF18232A);for(PuppetAnimation.Interpolation value:PuppetAnimation.Interpolation.values())g.drawString(font,tr("interpolation_"+value.name().toLowerCase(Locale.ROOT)),menuX+6,menuY+5+value.ordinal()*20,value==interpolation?CYAN:TEXT,false);}
         if(keyMenu){g.fill(keyMenuX-2,keyMenuY-2,keyMenuX+134,keyMenuY+82,0xFF18232A);String[] actions={"edit_transition","key_copy","key_paste","delete_key"};for(int n=0;n<actions.length;n++){int color=(n==0||n==1||n==3)&&selectedKeys.isEmpty()||n==2&&!keyframes.hasClipboard()?0xFF77838A:TEXT;g.drawString(font,tr(actions[n]),keyMenuX+6,keyMenuY+5+n*20,color,false);}}
        if(historyMenu){g.fill(menuX-2,menuY-2,width-8,menuY+182,0xFF18232A);g.drawString(font,tr("history_count",undo.size(),redo.size()),menuX+6,menuY+5,CYAN,false);ArrayList<EditState> entries=new ArrayList<>(undo);entries.addAll(redo);for(int n=historyScroll;n<Math.min(entries.size(),historyScroll+8);n++){EditState entry=entries.get(n);String label=(n<undo.size()?"↶ ":"↷ ")+tr(entry.action).getString()+" · "+tr(entry.bone.id).getString()+" @"+number(entry.tick);g.drawString(font,font.plainSubstrByWidth(label,width-menuX-22),menuX+6,menuY+25+(n-historyScroll)*20,TEXT,false);}}
        if(event()==null&&mx>right&&(my>=88&&my<136||dialChannels().length>3&&my>=158&&my<206))g.renderTooltip(font,tr("dial_help"),mx,my);
        else if(mx>left&&mx<right&&my>=timeline-28&&my<timeline)g.renderTooltip(font,tr("navigation_help"),mx,my);
        g.pose().popPose();
    }
    private void clip(GuiGraphics g,int x1,int y1,int x2,int y2) {
        g.enableScissor((int)(x1*uiScale),(int)(y1*uiScale),(int)Math.ceil(x2*uiScale),(int)Math.ceil(y2*uiScale));
    }
    private void dial(GuiGraphics g,int x,int y,int radius,float value,int color,String label,boolean active) {
        for(int dy=-radius;dy<=radius;dy++) {
            int half=(int)Math.sqrt(radius*radius-dy*dy);g.fill(x-half,y+dy,x+half+1,y+dy+1,0xFF1C2931);
        }
        float[] previous=null;
        for(int n=0;n<=48;n++) {
            double angle=n*Math.PI/24;float[] p={(float)(x+Math.cos(angle)*radius),(float)(y+Math.sin(angle)*radius)};
            if(previous!=null)line(g,previous,p,active?TEXT:color);previous=p;
        }
        double angle=Math.toRadians(value-90);line(g,new float[]{x,y},new float[]{x+(float)Math.cos(angle)*(radius-3),y+(float)Math.sin(angle)*(radius-3)},color);
        if(!label.isEmpty())g.drawCenteredString(font,label,x,y-4,color);
    }
    private boolean hasChildren(SkeletonDefinition node){for(SkeletonDefinition child:SkeletonDefinition.values())if(parent(child)==node)return true;return false;}
    private int depth(SkeletonDefinition node){int depth=0;for(SkeletonDefinition p=parent(node);p!=null;p=parent(p))depth++;return depth;}
    private void rowControls(GuiGraphics g,int y,SkeletonDefinition node) {
        int x=left-34,color=hidden(node)?0xFF75818A:CYAN;float[] prev=null;
        for(int n=0;n<=16;n++){double a=n*Math.PI/8;float[] p={(float)(x+Math.cos(a)*6),(float)(y+8+Math.sin(a)*3)};if(prev!=null)line(g,prev,p,color);prev=p;}
        if(hidden(node))line(g,new float[]{x-5,y+13},new float[]{x+5,y+3},color);else g.fill(x-1,y+7,x+2,y+10,color);
        int lockX=left-17;g.renderOutline(lockX-4,y+7,9,7,locked(node)?AMBER:0xFF83949F);g.renderOutline(lockX-3,y+3,7,6,locked(node)?AMBER:0xFF83949F);
    }
    private void renderTree(GuiGraphics g,int mx,int my) {
        treeTip=null;
        List<SkeletonDefinition> nodes=treeNodes();int visible=Math.max(1,(timeline-118)/18);treeScroll=Math.max(0,Math.min(treeScroll,nodes.size()-visible));
        for(int n=treeScroll;n<nodes.size()&&n<treeScroll+visible;n++) {
            SkeletonDefinition node=nodes.get(n);int y=92+(n-treeScroll)*18,indent=6+depth(node)*9;
            if(selection.contains(node)&&selected)g.fill(3,y,left-3,y+17,0xFF395C65);
            if(hasChildren(node))g.drawString(font,collapsed.contains(node)?"▸":"▾",indent,y+5,TEXT,false);
            String type=nodeType(node);int color=type.equals("type_bone")?CYAN:type.equals("type_joint")?AMBER:type.equals("type_skin")?0xFFB99DDF:0xFFA5B8D0;
            g.drawString(font,type.equals("type_bone")?"B":type.equals("type_joint")?"J":type.equals("type_skin")?"S":type.equals("type_item")?"I":"E",indent+10,y+5,color,false);
            g.drawString(font,font.plainSubstrByWidth(tr(node.id).getString(),Math.max(8,left-indent-64)),indent+20,y+5,hidden(node)?0xFF83949F:TEXT,false);rowControls(g,y,node);
            if(mx<left&&my>=y&&my<y+18)treeTip=tr(type).append(" · ").append(tr(mx>left-44?(mx>left-25?"lock_help":"visibility_help"):"generated_help"));
        }
    }
    private void renderTimeline(GuiGraphics g) {
        int ruler=timeline+94,start=timeline+130;
        g.drawString(font,font.plainSubstrByWidth(tr("key_selection_count",selectedKeys.size()).getString(),left-16),8,timeline+83,CYAN,false);
        clip(g,left+1,timeline+78,right-5,height-18);
        int step=1;while(step*pixelsPerTick<38)step*=2;
        for(int n=Math.max(0,(int)viewStart/step*step);timeX(n)<right-5&&n<=clip.duration();n+=step) {
            int x=(int)timeX(n);g.fill(x,ruler,x+1,height-18,0xFF414A4F);g.drawString(font,Integer.toString(n),x+2,ruler-10,TEXT,false);
        }
        g.disableScissor();
        g.fill(0,start-34,right-5,start-18,0xFF364349);g.drawString(font,tr("script_track"),6,start-29,0xFFC897EA,false);
        clip(g,left+1,start-34,right-5,start-18);
        for(PuppetAnimation.ScriptEvent event:clip.events()) {
            int x=(int)timeX(event.tick()),color=!event.enabled()?0xFF7B8589:event.id().equals(selectedEvent)?TEXT:0xFFC897EA;
            g.fill(x-2,start-32,x+3,start-20,color);g.drawString(font,event.label().trim().isEmpty()?"S":event.label(),x+5,start-29,color,false);
            if(dragEvent&&event.id().equals(selectedEvent))g.fill((int)timeX(eventOriginalTick+keyDragDelta)-2,start-32,(int)timeX(eventOriginalTick+keyDragDelta)+3,start-20,AMBER);
        }
        g.disableScissor();
        g.fill(0,start-17,right-5,start-1,0xFF303C43);g.drawString(font,tr(behaviorGroup==1?"projectile_events":behaviorGroup==2?"melee_events":"behavior_events"),6,start-12,behaviorGroup==2?AXES[0]:0xFFEDA35D,false);
        clip(g,left+1,start-17,right-5,start-1);
        if(behaviorGroup==1){int x=(int)timeX(clip.projectileAnchor());g.fill(x-1,start-17,x+2,start-1,0xFFEDA35D);g.drawString(font,tr("actual_projectile"),x+5,start-12,0xFFEDA35D,false);}
        if(behaviorGroup==2)for(PuppetBehaviors.Marker m:clip.markers()){int x=(int)timeX(m.tick());g.fill(x-1,start-17,x+2,start-1,AXES[0]);g.drawString(font,"M"+(m.order()+1),x+4,start-12,AXES[0],false);}
        g.disableScissor();
        List<Track> rows=tracks();int visible=Math.max(1,(height-18-start)/16);
        trackScroll=Math.max(0,Math.min(trackScroll,rows.size()-visible));
        for(int n=trackScroll;n<rows.size()&&n<trackScroll+visible;n++) {
            Track row=rows.get(n);int y=start+(n-trackScroll)*16;
            g.fill(0,y,right-5,y+15,selection.contains(row.bone)?0xFF37494E:n%2==0?0xFF30373A:0xFF2B3235);
            Component label=row.channel<0?tr(row.bone.id):tr(CHANNELS[row.channel]);
            if(row.channel<0){if(hasChildren(row.bone))g.drawString(font,openTrackNodes.contains(row.bone)?"▾":"▸",4,y+4,TEXT,false);g.drawString(font,expandedTracks.contains(row.bone)?"▴":"≡",left-54,y+4,CYAN,false);rowControls(g,y,row.bone);}
            g.drawString(font,font.plainSubstrByWidth(label.getString(),left-78),row.channel<0?17:25,y+4,row.channel==activeChannel&&row.bone==bone?AMBER:hidden(row.bone)?0xFF83949F:TEXT,false);
            clip(g,left+1,start,right-5,height-18);
            LinkedHashSet<Double> drawn=new LinkedHashSet<Double>();
            List<KeyRef> refs=rowKeys(row);
            for(KeyRef ref:refs)if(drawn.add(ref.tick)) {
                boolean chosen=refs.stream().anyMatch(r->r.tick==ref.tick&&selectedKeys.contains(r));
                int x=(int)timeX(ref.tick),color=chosen?CYAN:AMBER;
                for(int d=-4;d<=4;d++)g.fill(x-4+Math.abs(d),y+8+d,x+5-Math.abs(d),y+9+d,color);
                if(dragKeys&&chosen)g.fill((int)timeX(ref.tick+keyDragDelta)-2,y+5,(int)timeX(ref.tick+keyDragDelta)+3,y+12,TEXT);
            }
            g.disableScissor();
        }
        clip(g,left+1,ruler,right-5,height-18);
        if(behaviorGroup==1){int anchor=(int)timeX(clip.projectileAnchor());g.fill(anchor,ruler,anchor+1,height-18,0xBBEDA35D);}
        if(behaviorGroup==2)for(PuppetBehaviors.Marker marker:clip.markers()){int markerX=(int)timeX(marker.tick());g.fill(markerX,ruler,markerX+1,height-18,0xAAE57575);}
        int x=(int)timeX(tick);g.fill(x,ruler,x+1,height-18,CYAN);
        if(selecting) {
            int x1=(int)Math.min(selectionX,selectionEndX),x2=(int)Math.max(selectionX,selectionEndX);
            int y1=(int)Math.min(selectionY,selectionEndY),y2=(int)Math.max(selectionY,selectionEndY);
            g.fill(x1,y1,x2,y2,0x3368BFC2);g.renderOutline(x1,y1,Math.max(1,x2-x1),Math.max(1,y2-y1),CYAN);
        }
        g.disableScissor();
    }
    public float[] project(Vector3f p) {
        return project(p,0,0);
    }
    public float[] project(Vector3f p,float u,float textureV) {
        Vector4f v=new Vector4f(p,1);PuppetMesh.projection().transform(v);
        return new float[]{(v.x/v.w+1)*actualWidth()/uiScale/2,(1-v.y/v.w)*actualHeight()/uiScale/2,v.z/v.w,u,textureV};
    }
    public void projectQuad(SkeletonDefinition node,float[][] quad) {projectQuad(node,quad,PuppetClient.armorTexture!=null?PuppetClient.armorTexture:npc.textureLocation);}
    public void projectQuad(SkeletonDefinition node,float[][] quad,net.minecraft.util.ResourceLocation texture) {picking.add(node,quad,texture);}
    public void projectAttachmentControls(SkeletonDefinition node,top.cnpclines.puppet.math.org.joml.Matrix4f matrix) {
        if(bone!=node)return;
        shoulder=project(matrix.transformPosition(new Vector3f()));
        rings.clear();axisHandles.clear();axisSteps.clear();projectRings(matrix,new Vector3f());
    }
    public void projectSkeleton(top.cnpclines.puppet.math.org.joml.Matrix4f base,SkeletonPose rig) {
        if(!rings.isEmpty())return;
        top.cnpclines.puppet.math.org.joml.Matrix4f matrix=new top.cnpclines.puppet.math.org.joml.Matrix4f(base).scale(1/16f).mul(rig.matrix(bone)).scale(16);
        shoulder=project(matrix.transformPosition(new Vector3f()));projectRings(matrix,new Vector3f());
        if(mode==0&&deformationChannels(bone).length>0) {
            SkeletonDefinition owner=bone.bendable?bone:bone==SkeletonDefinition.WAIST_SIDE?SkeletonDefinition.TORSO:parent(bone);
            top.cnpclines.puppet.math.org.joml.Matrix4f jointMatrix=new top.cnpclines.puppet.math.org.joml.Matrix4f(base).scale(1/16f).mul(rig.matrix(owner));
            Vector3f point=new Vector3f(0,owner.minY()+12*rig.get(owner).bendPosition(),0);
            float[] joint=project(jointMatrix.transformPosition(point));
            for(int channel:deformationChannels(bone)) {
                if(channel==9)hinge=joint.clone();
                if(channel==16)sideHinge=new float[]{joint[0]+(bone==SkeletonDefinition.TORSO?32:0),joint[1]};
            }
        }
    }
    private void projectRings(top.cnpclines.puppet.math.org.joml.Matrix4f matrix,Vector3f center) {
        if(!rings.isEmpty())return;
        Vector3f origin=matrix.transformPosition(new Vector3f(center));
        viewSelection=previewInverse.transformPosition(new Vector3f(origin));
        top.cnpclines.puppet.math.org.joml.Matrix4f frame=new top.cnpclines.puppet.math.org.joml.Matrix4f(matrix);
        // Offsets are in the parent's frame, before the selected bone's Euler rotation and scale.
        if(mode==2)frame.scale(pose.sx()==0?1:1/pose.sx(),pose.sy()==0?1:1/pose.sy(),pose.sz()==0?1:1/pose.sz())
            .rotateX(-SkeletonPose.rad(pose.x())).rotateY(-SkeletonPose.rad(pose.y())).rotateZ(-SkeletonPose.rad(pose.z()));
        for(int axis=0;axis<3;axis++) {
            float[] end=project(frame.transformDirection(new Vector3f(axis==0?1/16f:0,axis==1?1/16f:0,axis==2?1/16f:0)).add(origin));
            axisSteps.add(new float[]{end[0]-shoulder[0],end[1]-shoulder[1]});
        }
        // Screen-sized controls stay usable when zoomed out or when the selected bone is scaled.
        for(int axis=0;axis<3;axis++)if(frame.getColumn(axis,new Vector3f()).lengthSquared()<1e-12f)frame.setColumn(axis,new Vector4f(axis==0?1:0,axis==1?1:0,axis==2?1:0,0));
        frame.normalize3x3();float longest=0;
        for(int axis=0;axis<3;axis++) {
            float[] end=project(frame.transformDirection(new Vector3f(axis==0?1:0,axis==1?1:0,axis==2?1:0)).add(origin));
            longest=Math.max(longest,(float)Math.hypot(end[0]-shoulder[0],end[1]-shoulder[1]));
        }
        float radius=44/Math.max(.001f,longest);
        for(int axis=0;axis<3;axis++) {
            List<float[]> ring=new ArrayList<>();
            if(mode!=0){ring.add(shoulder.clone());ring.add(project(frame.transformDirection(new Vector3f(axis==0?radius:0,axis==1?radius:0,axis==2?radius:0)).add(origin)));rings.add(ring);axisHandles.add(ring.get(1));continue;}
            top.cnpclines.puppet.math.org.joml.Matrix4f rotationFrame=new top.cnpclines.puppet.math.org.joml.Matrix4f(frame);
            if(axis>=1)rotationFrame.rotateX(-SkeletonPose.rad(pose.x()));
            if(axis==2)rotationFrame.rotateY(-SkeletonPose.rad(pose.y()));
            for(int i=0;i<=48;i++) {
                float a=(float)(i*Math.PI*2/48),u=(float)Math.cos(a)*radius,v=(float)Math.sin(a)*radius;
                Vector3f point=new Vector3f(axis==0?0:u,axis==1?0:axis==0?u:v,axis==2?0:v);
                ring.add(project(rotationFrame.transformDirection(point).add(origin)));
            }
            rings.add(ring);
            int label=axis==0?0:axis==1?24:6;
            if(ring.get(label)[2]>shoulder[2])label=(label+24)%48;
            axisHandles.add(ring.get(label));
        }
    }
    private int hitGizmo(double x,double y) {
        if(!selected||clock.playing||locked(bone)||event()!=null||x<=left||x>=right||y<=88||y>=timeline-28)return -1;
        int handle=hitAxisHandle(x,y);if(handle>=0)return handle;
        if(sideHinge!=null){double r=Math.hypot(x-sideHinge[0],y-sideHinge[1]);if(r>=6&&r<=16)return 16;}
        if(hinge!=null){double r=Math.hypot(x-hinge[0],y-hinge[1]);if(r>=6&&r<=16)return 9;}
        double best=10;int channel=-1;
        for(int axis=0;axis<rings.size();axis++)for(int n=1;n<rings.get(axis).size();n++) {
            float[] a=rings.get(axis).get(n-1);float[] b=rings.get(axis).get(n);
            if(mode==0&&(a[2]+b[2])/2>shoulder[2])continue;
            double dx=b[0]-a[0],dy=b[1]-a[1],length=dx*dx+dy*dy;
            if(length<.001||mode!=0&&length<100)continue;
            double t=Math.max(0,Math.min(1,((x-a[0])*dx+(y-a[1])*dy)/length));
            double distance=Math.hypot(x-a[0]-t*dx,y-a[1]-t*dy);
            if(distance<best){best=distance;channel=mode*3+axis;}
        }
        return channel;
    }
    private int hitAxisHandle(double x,double y) {
        for(int axis=0;axis<axisHandles.size();axis++) {
            float[] handle=axisHandles.get(axis);
            if(Math.abs(x-handle[0])<=8&&Math.abs(y-handle[1])<=8)return mode*3+axis;
        }
        return -1;
    }
    private float dragAngleAt(double x,double y) {
        double dx=x-dragCenter[0],dy=y-dragCenter[1],det=dragU[0]*dragV[1]-dragU[1]*dragV[0];
        return (float)Math.atan2((dragU[0]*dy-dragU[1]*dx)/det,(dx*dragV[1]-dy*dragV[0])/det);
    }
    private void beginTransform(int channel,double x,double y,float[] center) {
        dragAxis=activeChannel=channel;dragPose=pose;dragDelta=0;dragChanged=false;dragSign=1;dragV=null;
        clickBone=null;transformX=x;transformY=y;
        dragCenter=center==null?null:center.clone();
        if(center!=null){dragU=new float[]{1,0};dragV=new float[]{0,1};}
        else {
            List<float[]> ring=rings.get(channel%3);
            if(mode==0) {
                dragCenter=shoulder.clone();dragSign=channel==1?-1:1;
                float[] u=ring.get(0);float[] v=ring.get(12);
                dragU=new float[]{u[0]-shoulder[0],u[1]-shoulder[1]};dragV=new float[]{v[0]-shoulder[0],v[1]-shoulder[1]};
                double det=dragU[0]*dragV[1]-dragU[1]*dragV[0];
                if(Math.abs(det)<=.12*Math.hypot(dragU[0],dragU[1])*Math.hypot(dragV[0],dragV[1])) {
                    // An edge-on ring has no invertible ellipse; use its tangent at the grabbed segment.
                    double best=Double.POSITIVE_INFINITY;float[] tangent=null;
                    for(int n=1;n<ring.size();n++) {
                        float[] a=ring.get(n-1);float[] b=ring.get(n);
                        if((a[2]+b[2])/2>shoulder[2])continue;
                        double dx=b[0]-a[0],dy=b[1]-a[1],length=dx*dx+dy*dy;
                        if(length<.001)continue;
                        double t=Math.max(0,Math.min(1,((x-a[0])*dx+(y-a[1])*dy)/length));
                        double distance=Math.hypot(x-a[0]-t*dx,y-a[1]-t*dy);
                        if(distance<best){best=distance;tangent=new float[]{(float)(dx*24/Math.PI),(float)(dy*24/Math.PI)};}
                    }
                    dragU=tangent;dragV=null;
                }
            } else if(mode==1) {
                float[] a=ring.get(0);float[] b=ring.get(ring.size()-1);dragU=new float[]{b[0]-a[0],b[1]-a[1]};
                dragSign=pose.value(channel)==0?1:pose.value(channel);
            } else dragU=axisSteps.get(channel%3).clone();
        }
        if(dragV!=null)dragAngle=dragAngleAt(x,y);
    }
    private void finishDrag() {
        scrubbing=false;panning=false;orbiting=false;dragAxis=-1;dragButton=-1;divider=0;selecting=false;dragKeys=false;dragEvent=false;timePanning=false;pendingTrackPress=false;
        dragCenter=dragU=dragV=null;dragChanged=false;clickBone=null;orbitCandidate=false;
    }
    private static void line(GuiGraphics g,float[] a,float[] b,int color) {
        line(g,a,b,color,1);
    }
    private static void line(GuiGraphics g,float[] a,float[] b,int color,int thickness) {
        float dx=b[0]-a[0],dy=b[1]-a[1],length=(float)Math.hypot(dx,dy);
        if(length<.001f)return;
        float nx=-dy/length*thickness/2,ny=dx/length*thickness/2;
        g.line(a,b,color,thickness);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        x/=uiScale;y/=uiScale;
        if(dragButton>=0) {
            if(button==dragButton)endDrag(); // A new press proves the previous release was missed.
            else {if(button==1&&dragAxis>=0){if(dragChanged)history(false);finishDrag();}return true;}
        }
        boolean handled=clickAt(x,y,button);
        if(handled&&(divider!=0||timePanning||dragEvent||selecting||pendingTrackPress||dragKeys||scrubbing||panning||orbiting||orbitCandidate||dragAxis>=0))dragButton=button;
        return handled;
    }
    private boolean clickAt(double x,double y,int button) {
        if(getFocused() instanceof EditBox&&getFocused().isFocused()&&!getFocused().isMouseOver(x,y)) {
            if(!commitFields())return true;setFocused(null);
        }
        if(keyMenu){keyMenu=false;int row=(int)(y-keyMenuY)/20;if(button==0&&x>=keyMenuX&&x<keyMenuX+132&&y>=keyMenuY&&row<4)switch(row){case 0:editCurve();break;case 1:copiedEvent=null;copyKeys();break;case 2:pasteKeys(contextTick);break;case 3:if(!selectedKeys.isEmpty())deleteKeys();break;}return true;}
        if(interpolationMenu){interpolationMenu=false;int row=(int)(y-menuY)/20;if(x>=menuX&&x<width-8&&y>=menuY&&row<PuppetAnimation.Interpolation.values().length){interpolation=PuppetAnimation.Interpolation.values()[row];setSelectedInterpolation();rebuildWidgets();}return true;}
        if(historyMenu){historyMenu=false;int row=historyScroll+(int)(y-menuY-20)/20;if(x>=menuX&&x<width-8&&y>=menuY+20&&y<menuY+180&&row<undo.size()+redo.size()){boolean forward=row>=undo.size();int count=forward?row-undo.size()+1:row+1;for(int n=0;n<count;n++)history(forward);}return true;}
        if(eventMenu) {
            eventMenu=false;
            if(x>=menuX&&x<=menuX+144&&y>=menuY&&y<menuY+80){int action=(int)(y-menuY)/20;PuppetAnimation.ScriptEvent event=event();if(event!=null)switch(action){case 0:copiedEvent=event;break;case 1:rebuildWidgets();setFocused(eventTime);eventTime.setFocused(true);break;case 2:change(clip.event(new PuppetAnimation.ScriptEvent(event.id(),event.tick(),!event.enabled(),event.policy(),event.label(),event.language(),event.scripts())));rebuildWidgets();break;case 3:deleteEvent();break;}return true;}
        }
        if(button==0&&y>30&&y<timeline&&Math.abs(x-left)<3){divider=1;return true;}
        if(button==0&&y>30&&y<height-18&&Math.abs(x-right)<3){divider=2;return true;}
        if(button==0&&x<right&&Math.abs(y-timeline)<3){divider=3;return true;}
        if(super.mouseClicked(x,y,button)){if(!children().contains(getFocused()))setFocused(null);return true;}
        setFocused(null);
        if(button==0&&x<left&&y>=92&&y<timeline-28) {
            int row=treeScroll+(int)(y-92)/18;List<SkeletonDefinition> nodes=treeNodes();if(row>=nodes.size())return true;SkeletonDefinition node=nodes.get(row);
            if(x>left-25){if(!locked.remove(node))locked.add(node);return true;}
            if(x>left-44){if(!hidden.remove(node))hidden.add(node);return true;}
            if(x<19+depth(node)*9&&hasChildren(node)){if(!collapsed.remove(node))collapsed.add(node);return true;}
            if(commitFields())choose(node,hasControlDown()||hasShiftDown());return true;
        }
        if(button==0&&!clock.playing&&!locked(bone)&&event()==null&&x>right) {
            int cell=(width-right-16)/3;
            int[] channels=dialChannels();
            for(int n=0;n<channels.length;n++) {
                float cx=right+8+n%3*cell+cell/2f,cy=111+n/3*70;double radius=Math.hypot(x-cx,y-cy);
                if(radius>30)continue;
                int channel=channels[n];long now=Minecraft.getSystemTime();
                if(lastDial==channel&&now-dialClick<250){reset(1<<channel);lastDial=-1;return true;}
                lastDial=channel;dialClick=now;
                beginTransform(channel,x,y,new float[]{cx,cy});return true;
            }
        }
        if(x<right&&y>timeline+78&&y<height-18) {
            if(button==2){timePanning=true;return true;}
            if(y>=timeline+96&&y<timeline+112&&button==1) {
                PuppetAnimation.ScriptEvent hit=clip.events().stream().filter(e->Math.abs(timeX(e.tick())-x)<9).findFirst().orElse(null);
                if(hit!=null){selectedEvent=hit.id();selected=false;eventMenu=true;menuX=Math.min(right-150,(int)x);menuY=Math.min(height-106,(int)y);rebuildWidgets();}return true;
            }
            if(button==1&&x>left&&y>=timeline+130) {
                if(!commitEdits())return true;
                int index=trackScroll+(int)(y-timeline-130)/16;List<Track> rows=tracks();if(index<0||index>=rows.size())return true;
                Track row=rows.get(index);List<KeyRef> hits=hitKeys(row,x);
                if(hits.isEmpty())selectedKeys.clear();
                else if(!hits.stream().allMatch(selectedKeys::contains)){selectedKeys.clear();selectedKeys.addAll(hits);}
                choose(row.bone,false);if(row.channel>=0)activeChannel=row.channel;loadCurveSelection();inspectorSection=3;rebuildWidgets();
                contextTick=hits.isEmpty()?Math.max(0,Math.min(72000,timeAt(x))):hits.get(0).tick();keyMenuX=Math.max(left+4,Math.min(right-136,(int)x));keyMenuY=Math.min(height-82,(int)y);keyMenu=true;return true;
            }
            if(button!=0)return false;
            if(y<timeline+96&&x>left){scrubbing=true;scrubAt(x);return true;}
            if(y<timeline+112) {
                PuppetAnimation.ScriptEvent hit=clip.events().stream().filter(e->Math.abs(timeX(e.tick())-x)<7).findFirst().orElse(null);
                if(hit!=null) {
                    boolean twice=hit.id().equals(selectedEvent)&&Minecraft.getSystemTime()-eventClick<250;
                    selectedEvent=hit.id();selectedKeys.clear();selected=false;eventClick=Minecraft.getSystemTime();
                    eventOriginalTick=hit.tick();keyDragTick=timeAt(x);keyDragDelta=0;dragEvent=true;rebuildWidgets();
                    if(twice){dragEvent=false;editScript();}
                }
                return true;
            }
            if(y<timeline+130){if((behaviorGroup==1||behaviorGroup==2)&&commitEdits())mc.displayGuiScreen(new PuppetBehaviorScreen(this,clip,bindings,editSlot));return true;}
            int index=trackScroll+(int)(y-timeline-130)/16;List<Track> rows=tracks();
            if(index<0||index>=rows.size())return true;
            Track row=rows.get(index);
            if(x<left) {
                if(row.channel<0){
                    if(x>left-25){if(!locked.remove(row.bone))locked.add(row.bone);return true;}
                    if(x>left-44){if(!hidden.remove(row.bone))hidden.add(row.bone);return true;}
                    if(x>left-64){if(!expandedTracks.remove(row.bone))expandedTracks.add(row.bone);return true;}
                    if(x<16&&hasChildren(row.bone)){if(!openTrackNodes.remove(row.bone))openTrackNodes.add(row.bone);return true;}
                }
                choose(row.bone,hasControlDown()||hasShiftDown());if(row.channel>=0)activeChannel=row.channel;return true;
            }
            List<KeyRef> hits=hitKeys(row,x);
            if(!hits.isEmpty()) {
                long now=Minecraft.getSystemTime();
                boolean twice=hits.get(0).equals(lastKeyClick)&&now-keyClickAt<300&&!hasControlDown()&&!hasShiftDown();
                lastKeyClick=hits.get(0);keyClickAt=now;
                boolean already=hits.stream().allMatch(selectedKeys::contains);
                if(!hasControlDown()&&!hasShiftDown()&&!already)selectedKeys.clear();
                if(hasControlDown()&&already)selectedKeys.removeAll(hits);else selectedKeys.addAll(hits);
                select(row.bone);if(row.channel>=0)activeChannel=row.channel;
                scrub(hits.get(0).tick);focusKeySelection();loadCurveSelection();rebuildWidgets();
                if(twice){lastKeyClick=null;editCurve();return true;}
                keyDragTick=timeAt(x);keyDragDelta=0;keyDragClip=clip;dragKeys=!selectedKeys.isEmpty()&&!locked(row.bone);
            } else {
                lastKeyClick=null;
                if(!hasShiftDown()&&!hasControlDown())selectedKeys.clear();
                if(hasShiftDown()||hasControlDown()){selecting=true;selectionX=selectionEndX=x;selectionY=selectionEndY=y;}
                else {pendingTrackPress=true;trackPressAt=Minecraft.getSystemTime();pendingTrackX=x;pendingTrackY=y;selectionX=selectionEndX=x;selectionY=selectionEndY=y;}
            }
            return true;
        }
        if(x>left&&x<right&&y>88&&y<timeline-28) {
            if(button==1||button==2&&hasShiftDown()){panning=true;return true;}
            if(button==2){if(selected&&viewSelection!=null)setViewTarget(viewSelection);orbiting=true;return true;}
            if(button==0) {
                int channel=hitGizmo(x,y);
                if(channel>=0){beginTransform(channel,x,y,channel==9?hinge:channel==16?sideHinge:null);clickBone=hitAxisHandle(x,y)<0?pickBone(x,y):null;return true;}
                orbitCandidate=true;orbitStartX=x;orbitStartY=y;
                SkeletonDefinition hit=pickBone(x,y);
                if(hit!=null)choose(hit,hasControlDown()||hasShiftDown());
                return true;
            }
        }
        return false;
    }
    private SkeletonDefinition pickBone(double x,double y) {
        return picking.pick(x,y);
    }
    private void scrubAt(double x){scrub(timeAt(x));}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        x/=uiScale;y/=uiScale;dx/=uiScale;dy/=uiScale;
        if(dragButton>=0&&button!=dragButton)return false;
        if(orbitCandidate&&button==0) {
            if(Math.hypot(x-orbitStartX,y-orbitStartY)>4){orbitCandidate=false;orbiting=true;}
            else return true;
        }
        if(pendingTrackPress) {
            if(Minecraft.getSystemTime()-trackPressAt>=250){pendingTrackPress=false;selecting=true;selectionEndX=x;selectionEndY=y;}
            else if(Math.hypot(x-pendingTrackX,y-pendingTrackY)>4){pendingTrackPress=false;scrubbing=true;scrubAt(x);return true;}
        }
        if(divider!=0) {
            if(divider==1)leftRatio=(float)Math.max(.14,Math.min(.33,x/width));
            else if(divider==2)rightRatio=(float)Math.max(.23,Math.min(.33,1-x/width));
            else timelineRatio=(float)Math.max(.25,Math.min(.70,1-y/height));
            rebuildWidgets();return true;
        }
        if(timePanning){viewStart=Math.max(0,viewStart-dx/pixelsPerTick);return true;}
        if(dragEvent){keyDragDelta=Math.max(-eventOriginalTick,Math.min(clip.duration()-eventOriginalTick,Math.round(timeAt(x)-keyDragTick)));return true;}
        if(selecting){selectionEndX=x;selectionEndY=y;return true;}
        if(dragKeys) {
            double min=selectedKeys.stream().mapToDouble(KeyRef::tick).min().orElse(0),max=selectedKeys.stream().mapToDouble(KeyRef::tick).max().orElse(0);
            keyDragDelta=Math.max(-min,Math.min(clip.duration()-max,timeAt(x)-keyDragTick));if(keyDragDelta!=0)lastKeyClick=null;return true;
        }
        if(scrubbing){scrubAt(x);return true;}
        if(panning){focusX+=(float)dx;focusY+=(float)dy;return true;}
        if(orbiting){yaw=net.minecraft.util.math.MathHelper.wrapDegrees(yaw+(float)dx*.35f);pitch=net.minecraft.util.math.MathHelper.clamp(pitch+(float)dy*.35f,-89,89);return true;}
        if(dragAxis>=0) {
            // A click through a control selects the body; only an intentional drag changes the pose.
            if(clickBone!=null){if(Math.hypot(x-transformX,y-transformY)<3)return true;clickBone=null;}
            float delta;
            if(dragV!=null) {
                float angle=dragAngleAt(x,y),step=angle-dragAngle;
                if(step>Math.PI)step-=(float)Math.PI*2;if(step<-Math.PI)step+=(float)Math.PI*2;
                dragAngle=angle;
                delta=(float)Math.toDegrees(step)*dragSign;
                float factor=dragAxis>=3&&dragAxis<=5?.01f:dragAxis>=6&&dragAxis<=8?.05f:1;
                delta*=factor;
            } else {
                delta=(float)((dx*dragU[0]+dy*dragU[1])/(dragU[0]*dragU[0]+dragU[1]*dragU[1]))*dragSign;
                if(dragAxis<3)delta=(float)Math.toDegrees(delta);
            }
            if(delta==0)return true;
            dragDelta+=delta*(hasShiftDown()?.1f:1);
            float snapStep=dragAxis>=3&&dragAxis<=5?.1f:dragAxis>=6&&dragAxis<=8?.5f:5;
            float value=dragPose.value(dragAxis)+(hasControlDown()?Math.round(dragDelta/snapStep)*snapStep:dragDelta);
            if(value==pose.value(dragAxis))return true;
            if(!dragChanged){remember();dragChanged=true;lastDial=-1;}
            applyPose(pose.with(dragAxis,value),1<<dragAxis);
            activeChannel=dragAxis;poseEdited=true;clock.playing=false;status="pose_hint";refreshFields();return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        x/=uiScale;y/=uiScale;
        if(dragButton>=0&&button!=dragButton)return false;
        endDrag();
        return super.mouseReleased(x,y,button);
    }
    private void endDrag() {
        if(dragAxis>=0&&dragChanged&&autoKey)storePose(1<<activeChannel);
        if(clickBone!=null&&(clickBone!=bone||hasControlDown()||hasShiftDown()))choose(clickBone,hasControlDown()||hasShiftDown());
        if(dragKeys)moveKeys();
        if(dragEvent&&keyDragDelta!=0){change(clip.event(event().at((int)(eventOriginalTick+keyDragDelta))));rebuildWidgets();}
        if(pendingTrackPress&&Minecraft.getSystemTime()-trackPressAt>=250){pendingTrackPress=false;selecting=true;}
        if(pendingTrackPress)scrubAt(pendingTrackX);
        if(selecting) {
            List<Track> rows=tracks();int start=timeline+130;
            for(int n=trackScroll;n<rows.size();n++) {
                int rowY=start+(n-trackScroll)*16+8;if(rowY>=height-18)break;
                if(rowY<Math.min(selectionY,selectionEndY)||rowY>Math.max(selectionY,selectionEndY))continue;
                for(KeyRef ref:rowKeys(rows.get(n)))if(timeX(ref.tick)>=Math.min(selectionX,selectionEndX)&&timeX(ref.tick)<=Math.max(selectionX,selectionEndX))selectedKeys.add(ref);
            }
            focusKeySelection();loadCurveSelection();if(!selectedKeys.isEmpty())inspectorSection=3;rebuildWidgets();
        }
        finishDrag();
    }
    @Override public void removed(){endDrag();}
    @Override protected void resized(){endDrag();}
    @Override public boolean mouseScrolled(double x,double y,double amount) {
        x/=uiScale;y/=uiScale;
        if(dragButton>=0)return true;
        if(historyMenu){historyScroll=Math.max(0,Math.min(Math.max(0,undo.size()+redo.size()-8),historyScroll-(int)Math.signum(amount)));return true;}
        if(!commitFields())return true;
        if(x<right&&y>timeline) {
            if(x>left&&hasControlDown()) {
                double time=viewStart+(x-left-12)/pixelsPerTick;
                pixelsPerTick=Math.max(.25,Math.min(80,pixelsPerTick*Math.pow(1.2,amount)));
                viewStart=Math.max(0,time-(x-left-12)/pixelsPerTick);
            } else if(x>left&&hasShiftDown())viewStart=Math.max(0,viewStart-amount*30/pixelsPerTick);
            else trackScroll=Math.max(0,trackScroll-(int)Math.signum(amount)*2);
            return true;
        }
        for(int n=0;n<fields.size();n++)if(fields.get(n).isMouseOver(x,y)) {
            int channel=fieldChannels.get(n);if(locked(bone)||clock.playing)return true;remember();
            float step=channel>=3&&channel<=5||channel==11||channel==12?.01f:.5f;
            float value=pose.value(channel)+(float)amount*step*(hasShiftDown()?.1f:1);
            if(channel==11)value=Math.max(0,Math.min(1,value));if(channel==12)value=Math.max(.01f,Math.min(1,value));
            applyPose(pose.with(channel,value),1<<channel);activeChannel=channel;
            if(autoKey)storePose(1<<channel);refreshFields();return true;
        }
        if(x<left&&y<timeline){treeScroll=Math.max(0,Math.min(SkeletonDefinition.values().length-2,treeScroll-(int)Math.signum(amount)));rebuildWidgets();return true;}
        if(x>=right)return true;
        if(x>left&&x<right&&y>88&&y<timeline-28){
            int before=previewSize();zoom=net.minecraft.util.math.MathHelper.clamp(zoom*(float)Math.pow(1.12,amount),.15f,8);
            float ratio=previewSize()/(float)before,cx=(left+right)/2f,cy=timeline-72;
            focusX=(float)(x-cx-(x-cx-focusX)*ratio);focusY=(float)(y-cy-(y-cy-focusY)*ratio);return true;
        }
        return super.mouseScrolled(x,y,amount);
    }
    @Override public void mouseMoved(double x,double y) {super.mouseMoved(x/uiScale,y/uiScale);}
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==256&&dragButton>=0){if(dragAxis>=0&&dragChanged)history(false);finishDrag();return true;}
        if(dragButton>=0)return true;
        if(key==256&&(historyMenu||interpolationMenu||eventMenu||keyMenu)){historyMenu=interpolationMenu=eventMenu=keyMenu=false;return true;}
        if(getFocused() instanceof EditBox&&getFocused().isFocused()){
            boolean handled=getFocused().keyPressed(key,scan,modifiers);
            if(key==256){setFocused(null);refreshFields();if(durationInput!=null)durationInput.setValue(Integer.toString(clip.duration()));if(eventTime!=null){eventTime.setValue(Integer.toString(event().tick()));eventLabel.setValue(event().label());}return true;}
            return handled;
        }
        int command=2;
        if((modifiers&command)!=0) {
            if(key==90){history((modifiers&1)!=0);return true;}
            if(key==89){history(true);return true;}
            if(key==67){if(event()!=null)copiedEvent=event();else{copiedEvent=null;copyKeys();}return true;}
            if(key==86){if(copiedEvent!=null){PuppetAnimation.ScriptEvent e=copiedEvent;PuppetAnimation.ScriptEvent copy=new PuppetAnimation.ScriptEvent(java.util.UUID.randomUUID(),(int)Math.round(tick),e.enabled(),e.policy(),e.label(),e.language(),e.scripts());change(clip.event(copy));selectedEvent=copy.id();rebuildWidgets();}else pasteKeys();return true;}
            if(key==65){selectedKeys.clear();for(Track row:tracks())selectedKeys.addAll(rowKeys(row));loadCurveSelection();rebuildWidgets();return true;}
            if(key==83){send(PuppetPackets.SAVE);return true;}
        }
        if(key==261||key==259){if(event()!=null)deleteEvent();else deleteKeys();return true;}
        if(key==263||key==262){scrub(tick+(key==263?-1:1));return true;}
        if(key==32){if(clock.playing)clock.playing=false;else preview();return true;}
        if(key==70){focusSelection();return true;}
        if(key==268){fitView();return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose() {
        if(dirty||poseEdited||status.equals("input_pending")||status.equals("curve_invalid"))mc.displayGuiScreen(new ConfirmScreen(discard->{mc.displayGuiScreen(discard?returnTo:this);},tr("discard"),tr("discard_detail")));
        else mc.displayGuiScreen(returnTo);
    }
}
