package top.cnpclines.puppet.client;
import top.cnpclines.story.client.StoryClip;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import top.cnpclines.puppet.*;
import top.cnpclines.puppet.PuppetBehaviors.*;

/** Local binding drafts; only the workbench Save applies them to the server. */
public final class PuppetBehaviorScreen extends Screen {
    private final PuppetWorkbench parent;
    private PuppetAnimation.Clip clip;
    private final EnumMap<Slot,Binding> bindings=new EnumMap<>(Slot.class);
    private Slot slot=Slot.PROJECTILE,next=Slot.IDLE;
    private Mask mask;private End end;private boolean interruptible,repeat;
    private EditBox priority,transition,rate,bones,anchor,minGap,maxGap,markers;
    private String status="behavior_hint",detail="";
    private int x,y;
    private float uiScale=1;
    public PuppetBehaviorScreen(PuppetWorkbench parent,PuppetAnimation.Clip clip,Map<Slot,Binding> bindings) {
        this(parent,clip,bindings,null);
    }
    public PuppetBehaviorScreen(PuppetWorkbench parent,PuppetAnimation.Clip clip,Map<Slot,Binding> bindings,Slot selected) {
        super(tr("behaviors"));this.parent=parent;this.clip=clip;this.bindings.putAll(bindings);if(selected!=null)slot=selected;load();
    }
    private static Component tr(String key){return Component.translatable("cnpclines.puppet."+key);}
    private void load() {var b=bindings.getOrDefault(slot,PuppetBehaviors.defaults(slot,clip));mask=b.mask();end=b.end();next=b.next();interruptible=b.interruptible();repeat=b.repeat();}
    @Override protected void init() {
        int actualWidth=minecraft.getWindow().getGuiScaledWidth(),actualHeight=minecraft.getWindow().getGuiScaledHeight();
        uiScale=Math.min(1,Math.min(actualWidth/640f,actualHeight/380f));
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        x=Math.max(6,(width-620)/2);y=Math.max(8,(height-358)/2);
        int row=0;for(var target:Slot.values())if(!target.sprint()||PuppetBehaviors.sprintAvailable()) {
            button(x,y+28+row++*22,130,"slot_"+target.name().toLowerCase(java.util.Locale.ROOT),()->{slot=target;clip=bindings.getOrDefault(slot,PuppetBehaviors.defaults(slot,new PuppetAnimation.Clip(tr("untitled").getString(),30,Map.of(),false,true))).clip();load();rebuildWidgets();});
        }
        var b=bindings.getOrDefault(slot,PuppetBehaviors.defaults(slot,clip));
        priority=input(x+260,y+55,62,Integer.toString(b.priority()),"priority");
        transition=input(x+260,y+81,62,Integer.toString(b.transition()),"transition");
        rate=input(x+260,y+107,62,Float.toString(b.rate()),"speed");
        anchor=input(x+260,y+133,62,Integer.toString(clip.projectileAnchor()),"anchor");
        minGap=input(x+260,y+159,62,Float.toString(clip.minAttackGap()/20f),"min_gap");
        maxGap=input(x+260,y+185,62,Float.toString(clip.maxAttackGap()/20f),"max_gap");
        button(x+338,y+55,270,"mask_"+mask.name().toLowerCase(java.util.Locale.ROOT),()->{mask=Mask.values()[(mask.ordinal()+1)%Mask.values().length];relabel();});
        button(x+338,y+81,270,interruptible?"interrupt_yes":"interrupt_no",()->{interruptible=!interruptible;relabel();});
        button(x+338,y+107,270,repeat?"repeat_yes":"repeat_no",()->{repeat=!repeat;relabel();});
        button(x+338,y+133,270,"end_"+end.name().toLowerCase(java.util.Locale.ROOT),()->{end=End.values()[(end.ordinal()+1)%End.values().length];relabel();});
        button(x+338,y+159,270,"slot_"+next.name().toLowerCase(java.util.Locale.ROOT),()->{do{next=Slot.values()[(next.ordinal()+1)%Slot.values().length];}while(next.sprint()&&!PuppetBehaviors.sprintAvailable());relabel();});
        bones=input(x+338,y+208,270,String.join(",",b.bones()),"custom_bones");bones.setMaxLength(512);
        markers=input(x+150,y+254,458,clip.markers().stream().map(m->m.tick()+(m.interruptible()?"":"!")).collect(java.util.stream.Collectors.joining(",")),"attack_markers");markers.setMaxLength(512);
        button(x+150,y+282,148,"bind_current",this::apply);
        button(x+304,y+282,148,"edit_bound",()->{parent.editBehavior(slot);minecraft.setScreen(parent);});
        button(x+458,y+282,150,"unbind",()->{bindings.remove(slot);parent.replaceBindings(bindings);status="settings_applied";});
        button(x,y+282,130,"back",this::onClose);
    }
    // Keep input text while toggling controls; only the changed labels need updating.
    private void relabel() {
        var controls=children().stream().filter(c->c instanceof Button).map(c->(Button)c).filter(b->b.getX()==x+338).toList();
        String[] labels={"mask_"+mask.name().toLowerCase(java.util.Locale.ROOT),interruptible?"interrupt_yes":"interrupt_no",repeat?"repeat_yes":"repeat_no","end_"+end.name().toLowerCase(java.util.Locale.ROOT),"slot_"+next.name().toLowerCase(java.util.Locale.ROOT)};
        for(int n=0;n<controls.size();n++)controls.get(n).setMessage(tr(labels[n]));
    }
    private EditBox input(int left,int top,int length,String value,String key) {var field=new EditBox(font,left,top,length,19,tr(key));field.setMaxLength(12);field.setValue(value);addRenderableWidget(field);return field;}
    private void button(int left,int top,int length,String key,Runnable action) {addRenderableWidget(Button.builder(tr(key),b->action.run()).bounds(left,top,length,19).build());}
    private void apply() {
        try {
            var list=new ArrayList<Marker>();String text=markers.getValue().trim();
            if(!text.isEmpty())for(String value:text.split(",")) {
                boolean cancel=!value.trim().endsWith("!");int tick=Integer.parseInt(value.trim().replace("!",""));int order=list.size();
                UUID id=order<clip.markers().size()?clip.markers().get(order).id():UUID.randomUUID();list.add(new Marker(id,tick,order,cancel));
            }
            var resource=clip.behavior(list,Integer.parseInt(anchor.getValue()),Math.round(Float.parseFloat(minGap.getValue())*20),Math.round(Float.parseFloat(maxGap.getValue())*20));
            Set<String> selected=bones.getValue().isBlank()?Set.of():Set.copyOf(java.util.Arrays.stream(bones.getValue().split(",")).map(String::trim).toList());
            Binding binding=new Binding(resource,Integer.parseInt(priority.getValue()),interruptible,repeat,Integer.parseInt(transition.getValue()),mask,selected,Float.parseFloat(rate.getValue()),end,next);
            // Same external boundary as network/disk: reject bad markers, masks and intervals before changing the draft.
            PuppetState draft=new PuppetState();draft.clip=resource;draft.behaviors.bindings.put(slot,binding);PuppetNbt.read(PuppetNbt.write(draft));
            clip=resource;bindings.put(slot,binding);parent.replaceBinding(slot,binding);status="settings_applied";detail="";
        }catch(IllegalArgumentException ex){status="invalid";detail=ex.getMessage();}
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        // The page paints an opaque background before its content; suppress Screen.render's late blur.
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        mx=(int)(mx/uiScale);my=(int)(my/uiScale);g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,0xFF303638);g.fill(x+140,y+26,x+615,y+278,0xFF42494D);g.drawString(font,title,x,y,0xFFF0F0E4,false);
        g.drawString(font,Component.translatable("cnpclines.puppet.slot_"+slot.name().toLowerCase(java.util.Locale.ROOT)).append(" · "+clip.name()),x+150,y+32,0xFF68BFC2,false);
        String[] labels={"priority","transition","speed","anchor","min_gap","max_gap"};for(int n=0;n<labels.length;n++)g.drawString(font,tr(labels[n]),x+150,y+60+26*n,0xFFF0F0E4,false);
        g.drawString(font,tr("custom_bones"),x+338,y+194,0xFFF0F0E4,false);g.drawString(font,tr("attack_markers"),x+150,y+238,0xFFF0F0E4,false);
        g.drawWordWrap(font,detail.isEmpty()?tr(status):Component.literal(detail),x,y+310,610,0xFFE6B65C);
        var previousClip=StoryClip.CURRENT.get();
        StoryClip.CURRENT.set(new StoryClip.Viewport(0,0,uiScale));
        try {super.render(g,mx,my,partial);}
        finally {if(previousClip==null)StoryClip.CURRENT.remove();else StoryClip.CURRENT.set(previousClip);}
        g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){return super.mouseClicked(mx/uiScale,my/uiScale,button);}
    @Override public boolean mouseReleased(double mx,double my,int button){return super.mouseReleased(mx/uiScale,my/uiScale,button);}
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){return super.mouseDragged(mx/uiScale,my/uiScale,button,dx/uiScale,dy/uiScale);}
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double amount){return super.mouseScrolled(mx/uiScale,my/uiScale,horizontal,amount);}
    @Override public void mouseMoved(double mx,double my){super.mouseMoved(mx/uiScale,my/uiScale);}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
