package top.cnpclines.puppet.client;
import top.cnpclines.story.client.StoryClip;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import top.cnpclines.puppet.PuppetAnimation.Curve;

/** Local curve draft. Apply changes the selected keys; Cancel leaves them untouched. */
public final class PuppetCurveScreen extends Screen {
    private static final int TEXT=0xFFE5EBEF,CYAN=0xFF73CBD1,AMBER=0xFFE5B766;
    private final Screen parent;
    private final Consumer<Curve> apply;
    private Curve curve;
    private int x,y,size=250,handle;
    private boolean dragging;
    private float uiScale=1;
    private EditBox x1Field,y1Field,x2Field,y2Field;

    public PuppetCurveScreen(Screen parent,Curve initial,Consumer<Curve> apply) {
        super(tr("curve_editor"));this.parent=parent;this.curve=initial;this.apply=apply;
    }
    private static Component tr(String key){return Component.translatable("cnpclines.puppet."+key);}
    @Override protected void init() {
        int actualWidth=minecraft.getWindow().getGuiScaledWidth(),actualHeight=minecraft.getWindow().getGuiScaledHeight();
        uiScale=Math.min(1,Math.min(actualWidth/640f,actualHeight/410f));
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        x=(width-600)/2;y=(height-380)/2;dragging=false;
        x1Field=coordinate(x+322,y+112,"x1",curve.x1());x2Field=coordinate(x+448,y+112,"x2",curve.x2());
        y1Field=coordinate(x+322,y+136,"y1",curve.y1());y2Field=coordinate(x+448,y+136,"y2",curve.y2());
        button(x+322,y+164,118,"curve_handle_1",()->handle=0);
        button(x+448,y+164,118,"curve_handle_2",()->handle=1);
        button(x+322,y+188,244,"curve_reset",()->{curve=Curve.visual(.42f,0,.58f,1);syncFields();});
        button(x+322,y+284,118,"curve_apply",()->{if(commitFields()){apply.accept(curve);minecraft.setScreen(parent);}});
        button(x+448,y+284,118,"curve_cancel",this::onClose);
    }
    private EditBox coordinate(int left,int top,String label,float value) {
        var field=new EditBox(font,left,top,118,18,Component.literal(label));
        field.setMaxLength(8);field.setValue(number(value));
        field.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label+" · 0..1")));
        addRenderableWidget(field);return field;
    }
    private static String number(float value){return String.format(Locale.ROOT,"%.3f",value).replaceAll("0+$","").replaceAll("\\.$","");}
    private boolean commitFields() {
        try {
            float x1=Float.parseFloat(x1Field.getValue()),y1=Float.parseFloat(y1Field.getValue());
            float x2=Float.parseFloat(x2Field.getValue()),y2=Float.parseFloat(y2Field.getValue());
            if(!Float.isFinite(x1)||!Float.isFinite(y1)||!Float.isFinite(x2)||!Float.isFinite(y2)||x1<0||x1>x2||x2>1||y1<0||y1>1||y2<0||y2>1)return false;
            curve=Curve.visual(x1,y1,x2,y2);syncFields();return true;
        } catch(NumberFormatException error) {return false;}
    }
    private void syncFields() {
        if(x1Field==null)return;
        x1Field.setValue(number(curve.x1()));y1Field.setValue(number(curve.y1()));
        x2Field.setValue(number(curve.x2()));y2Field.setValue(number(curve.y2()));
    }
    private void button(int left,int top,int width,String key,Runnable action) {
        addRenderableWidget(Button.builder(tr(key),b->action.run()).bounds(left,top,width,20).build());
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        // The page paints an opaque background before its content; suppress Screen.render's late blur.
    }
    @Override public void render(GuiGraphics graphics,int mx,int my,float partial) {
        int mouseX=(int)(mx/uiScale),mouseY=(int)(my/uiScale);
        graphics.drawManaged(()->draw(graphics,mouseX,mouseY,partial));
    }
    private void draw(GuiGraphics g,int mx,int my,float partial) {
        g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,0xFF222C33);g.fill(x,y,x+600,y+380,0xFF303D46);
        g.drawString(font,title,x+20,y+16,TEXT,false);
        int left=x+40,top=y+52,bottom=top+size;
        g.fill(left,top,left+size+1,bottom+1,0xFF18232A);
        for(int n=0;n<=4;n++) {
            int step=n*size/4;
            g.fill(left+step,top,left+step+1,bottom+1,0xFF3B4B56);
            g.fill(left,top+step,left+size+1,top+step+1,0xFF3B4B56);
        }
        line(g,left,bottom,left+size,top,0xFF50616C);
        int ax=left+Math.round(curve.x1()*size),ay=bottom-Math.round(curve.y1()*size);
        int bx=left+Math.round(curve.x2()*size),by=bottom-Math.round(curve.y2()*size);
        line(g,left,bottom,ax,ay,AMBER);line(g,left+size,top,bx,by,CYAN);
        int previousX=left,previousY=bottom;
        for(int n=1;n<=size;n++) {
            int nextX=left+n,nextY=bottom-Math.round(curve.apply(n/(float)size)*size);
            line(g,previousX,previousY,nextX,nextY,TEXT);previousX=nextX;previousY=nextY;
        }
        g.fill(ax-4,ay-4,ax+5,ay+5,AMBER);g.fill(bx-4,by-4,bx+5,by+5,CYAN);
        int hx=handle==0?ax:bx,hy=handle==0?ay:by;g.renderOutline(hx-6,hy-6,13,13,TEXT);
        g.drawString(font,"1",ax+9,ay-4,AMBER,false);g.drawString(font,"2",bx+9,by-4,CYAN,false);
        g.drawString(font,"0",left-12,bottom-4,TEXT,false);g.drawString(font,"1",left-12,top-4,TEXT,false);
        g.drawString(font,"0",left-2,bottom+8,TEXT,false);g.drawString(font,"1",left+size-3,bottom+8,TEXT,false);
        g.drawCenteredString(font,tr("curve_time"),left+size/2,bottom+22,CYAN);
        g.drawString(font,tr("curve_value"),left,top-14,CYAN,false);
        g.drawWordWrap(font,tr("curve_visual_help"),x+322,y+52,244,TEXT);
        g.drawString(font,"x1",x+322,y+102,AMBER,false);g.drawString(font,"x2",x+448,y+102,AMBER,false);
        g.drawString(font,"y1",x+322,y+126,AMBER,false);g.drawString(font,"y2",x+448,y+126,AMBER,false);
        g.drawWordWrap(font,tr("curve_keyboard_help"),x+322,y+218,244,TEXT);
        g.drawWordWrap(font,tr("curve_outgoing_help"),x+20,y+344,560,0xFF9FAFB9);
        var previousClip=StoryClip.CURRENT.get();
        StoryClip.CURRENT.set(new StoryClip.Viewport(0,0,uiScale));
        try {super.render(g,mx,my,partial);}
        finally {if(previousClip==null)StoryClip.CURRENT.remove();else StoryClip.CURRENT.set(previousClip);}
        g.pose().popPose();
    }
    private static void line(GuiGraphics g,int x1,int y1,int x2,int y2,int color) {
        int steps=Math.max(Math.abs(x2-x1),Math.abs(y2-y1));
        for(int n=0;n<=steps;n++) {
            float t=steps==0?0:n/(float)steps;int x=Math.round(x1+(x2-x1)*t),y=Math.round(y1+(y2-y1)*t);
            g.fill(x,y,x+1,y+1,color);
        }
    }
    private void moveHandle(float px,float py) {
        px=Mth.clamp(px,0,1);py=Mth.clamp(py,0,1);
        curve=handle==0?Curve.visual(Math.min(px,curve.x2()),py,curve.x2(),curve.y2()):Curve.visual(curve.x1(),curve.y1(),Math.max(px,curve.x1()),py);
        syncFields();
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        mx/=uiScale;my/=uiScale;
        if(button==0) {
            double px=(mx-x-40)/size,py=1-(my-y-52)/size;
            double a=Math.hypot(px-curve.x1(),py-curve.y1()),b=Math.hypot(px-curve.x2(),py-curve.y2());
            if(mx>=x+40&&mx<=x+40+size&&my>=y+52&&my<=y+52+size){
                if(!commitFields())return true;
                handle=a<=b?0:1;dragging=true;setFocused(null);moveHandle((float)px,(float)py);return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if(dragging&&button==0){moveHandle((float)((mx/uiScale-x-40)/size),(float)(1-(my/uiScale-y-52)/size));return true;}
        return super.mouseDragged(mx/uiScale,my/uiScale,button,dx/uiScale,dy/uiScale);
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {if(button==0)dragging=false;return super.mouseReleased(mx/uiScale,my/uiScale,button);}
    @Override public void mouseMoved(double mx,double my){super.mouseMoved(mx/uiScale,my/uiScale);}
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(getFocused() instanceof EditBox field&&field.isFocused())return super.keyPressed(key,scan,modifiers);
        if(key==257||key==335) {if(commitFields())setFocused(null);return true;}
        if(key>=262&&key<=265) {
            float step=hasShiftDown()?.001f:.01f,px=handle==0?curve.x1():curve.x2(),py=handle==0?curve.y1():curve.y2();
            moveHandle(px+(key==262?step:key==263?-step:0),py+(key==265?step:key==264?-step:0));return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
