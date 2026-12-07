package top.cnpclines.puppet.client;
import top.cnpclines.story.client.StoryClip;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import top.cnpclines.puppet.PuppetAnimation.Clip;
import top.cnpclines.puppet.PuppetAnimation.Key;
import top.cnpclines.puppet.PuppetNbt;
import top.cnpclines.puppet.PuppetState;
import top.cnpclines.puppet.SkeletonDefinition;

/** Portable resources contain only Lines animation data; importing never changes the NPC driver. */
public final class PuppetResourceScreen extends Screen {
    private final PuppetWorkbench parent;
    private Clip clip;
    private final SkeletonDefinition source;
    private SkeletonDefinition target;
    private EditBox name,duration,speed,file;
    private String status="resource_hint";
    private String detail="";
    private int x,y;
    private float uiScale=1;

    public PuppetResourceScreen(PuppetWorkbench parent,Clip clip,SkeletonDefinition source) {
        super(tr("resources"));this.parent=parent;this.clip=clip;this.source=source;target=source;
    }
    private static Component tr(String key) {return Component.translatable("cnpclines.puppet."+key);}
    @Override protected void init() {
        int actualWidth=minecraft.getWindow().getGuiScaledWidth(),actualHeight=minecraft.getWindow().getGuiScaledHeight();
        uiScale=Math.min(1,Math.min(actualWidth/340f,actualHeight/340f));
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        x=width/2-150;y=Math.max(26,height/2-146);
        name=input(y+24,clip.name(),80,"name");
        duration=input(y+51,Integer.toString(clip.duration()),5,"duration");
        speed=input(y+78,Float.toString(clip.speed()),6,"speed");
        button(x,y+108,145,"apply_settings",this::apply);
        button(x+155,y+108,145,"duplicate_clip",()->{name.setValue((clip.name().length()>74?clip.name().substring(0,74):clip.name())+" copy");apply();});
        file=input(y+143,file==null?"animation.json":file.getValue(),100,"file_name");
        button(x,y+171,145,"import_clip",()->transfer(true));
        button(x+155,y+171,145,"export_clip",()->transfer(false));
        button(x,y+198,300,"open_folder",()->{
            try {Files.createDirectories(folder());net.minecraft.Util.getPlatform().openFile(folder().toFile());}
            catch(IOException ex){status="resource_error";detail=ex.getMessage();}
        });
        addRenderableWidget(Button.builder(tr(target.id),b->{target=SkeletonDefinition.values()[(target.ordinal()+1)%SkeletonDefinition.values().length];b.setMessage(tr(target.id));}).bounds(x,y+225,145,20).build());
        button(x+155,y+225,145,"copy_track",()->{
            var tracks=new LinkedHashMap<>(clip.tracks());tracks.put(target.id,clip.keys(source.id));
            clip=new Clip(clip.name(),clip.duration(),tracks,clip.loop(),clip.hold(),clip.speed(),clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap());parent.replaceClip(clip);status="track_copied";
        });
        button(x,y+252,145,"example",()->{clip=top.cnpclines.puppet.PuppetAnimation.example();parent.replaceClip(clip);rebuildWidgets();});
        button(x+155,y+252,145,"back",this::onClose);
    }
    private EditBox input(int top,String value,int length,String key) {
        var field=new EditBox(font,x+117,top,183,20,tr(key));field.setMaxLength(length);field.setValue(value);addRenderableWidget(field);return field;
    }
    private void button(int left,int top,int width,String key,Runnable action) {
        addRenderableWidget(Button.builder(tr(key),b->action.run()).bounds(left,top,width,20).build());
    }
    private Path folder() {return minecraft.gameDirectory.toPath().resolve("cnpclines/animations");}
    private void apply() {
        int ticks;float rate;
        try {ticks=Integer.parseInt(duration.getValue());rate=Float.parseFloat(speed.getValue());}
        catch(NumberFormatException ex){status="invalid";return;}
        int last=(int)Math.ceil(clip.tracks().values().stream().flatMap(List::stream).mapToDouble(Key::tick).max().orElse(0));
        last=Math.max(last,clip.events().stream().mapToInt(top.cnpclines.puppet.PuppetAnimation.ScriptEvent::tick).max().orElse(0));
        last=Math.max(last,Math.max(clip.projectileAnchor(),clip.markers().stream().mapToInt(top.cnpclines.puppet.PuppetBehaviors.Marker::tick).max().orElse(0)));
        if(name.getValue().isBlank()||ticks<Math.max(1,last)||ticks>72000||!Float.isFinite(rate)||rate<.05f||rate>20){status="invalid";return;}
        clip=new Clip(name.getValue(),ticks,clip.tracks(),clip.loop(),clip.hold(),rate,clip.events(),clip.markers(),clip.projectileAnchor(),clip.minAttackGap(),clip.maxAttackGap());parent.replaceClip(clip);status="settings_applied";
    }
    private void transfer(boolean importing) {
        String filename=file.getValue();
        if(!filename.matches("[\\p{L}\\p{N}_. -]+\\.(json|snbt)")){status="invalid";return;}
        Path path=folder().resolve(filename);
        String model=parent.npc.getType()==noppes.npcs.CustomEntities.entityNpcAlex?"alex":"standard";
        detail="";
        try {
            Files.createDirectories(folder());
            if(importing) {
                if(Files.size(path)>2*1024*1024){status="invalid";return;}
                // SNBT shares the exact disk/network boundary validator; no NPC root or external references are imported.
                var imported=filename.endsWith(".json")?PuppetNbt.readResource(Files.readString(path),model):PuppetNbt.readResource(TagParser.parseTag(Files.readString(path)),model);
                clip=imported;
                parent.replaceClip(clip);rebuildWidgets();status="imported";
            } else {
                // Both formats contain only the selected clip. CREATE_NEW never overwrites an existing file.
                Files.writeString(path,filename.endsWith(".json")?PuppetNbt.writeResource(clip,model):PuppetNbt.resourceTag(clip,model).toString(),StandardOpenOption.CREATE_NEW);status="exported";
            }
        } catch(java.nio.file.FileAlreadyExistsException ex){status="file_exists";}
        catch(IOException|com.mojang.brigadier.exceptions.CommandSyntaxException|IllegalArgumentException|com.google.gson.JsonParseException ex){status="resource_error";detail=ex.getMessage();}
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        // The page paints an opaque background before its content; suppress Screen.render's late blur.
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        mx=(int)(mx/uiScale);my=(int)(my/uiScale);g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,0xFF303638);g.drawString(font,title,x,y,0xFFF0F0E4,false);
        String[] labels={"name","duration","speed","file_name"};int[] tops={24,51,78,143};
        for(int n=0;n<labels.length;n++)g.drawString(font,tr(labels[n]),x,y+tops[n]+6,0xFFF0F0E4,false);
        g.drawWordWrap(font,detail.isEmpty()?tr(status):Component.literal(detail),x,Math.min(height-28,y+279),Math.min(width-x-8,460),0xFFE6B65C);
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
