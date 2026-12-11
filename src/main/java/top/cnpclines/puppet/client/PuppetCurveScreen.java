package top.cnpclines.puppet.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import top.cnpclines.puppet.PuppetAnimation.Curve;
import top.cnpclines.puppet.PuppetAnimation.CurveMode;
import top.cnpclines.puppet.PuppetAnimation.Interpolation;
import top.cnpclines.puppet.client.legacy.*;
import net.minecraft.util.math.MathHelper;

/** All edits are a local draft until Apply; leaving the page changes no keys. */
public final class PuppetCurveScreen extends Screen {
    private static final int TEXT=0xFFE5EBEF,CYAN=0xFF73CBD1,AMBER=0xFFE5B766,SIZE=280;
    private final Screen parent;
    private final BiConsumer<Curve,Boolean> apply;
    private final Component context,scope;
    private Curve curve,visualDraft;
    private Interpolation preset;
    private String equationDraft;
    private EditBox equationField;
    private final List<EditBox> pointFields=new ArrayList<EditBox>();
    private int x,y,handle;
    private boolean dragging,refreshing,validInput=true,shortestRotation;
    private Boolean rotationOverride;
    private float uiScale=1;

    public PuppetCurveScreen(Screen parent,Curve initial,boolean shortArc,Component context,Component scope,BiConsumer<Curve,Boolean> apply) {
        super(tr("curve_editor"));this.parent=parent;this.curve=initial;this.apply=apply;this.context=context;this.scope=scope;
        shortestRotation=shortArc;preset=initial.preset();equationDraft=initial.equation();
        visualDraft=initial.mode()==CurveMode.VISUAL?initial:Curve.visual(.42f,0,.58f,1);
    }
    private static Component tr(String key,Object...args){return Component.translatable("cnpclines.puppet."+key,args);}
    @Override protected void init() {
        int actualWidth=actualWidth(),actualHeight=actualHeight();
        uiScale=Math.min(1,Math.min(actualWidth/760f,actualHeight/540f));
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        x=(width-720)/2;y=(height-500)/2;dragging=false;equationField=null;pointFields.clear();
        for(final CurveMode mode:CurveMode.values()) {
            Button tab=addRenderableWidget(Button.builder(tr("curve_mode_"+mode.name().toLowerCase(Locale.ROOT)),b->switchMode(mode))
                .bounds(x+20+mode.ordinal()*228,y+88,220,20).build());tab.setTooltip(tr("curve_mode_help"));
        }
        int left=x+380;
        switch(curve.mode()) {
            case PRESET:
                for(final Interpolation value:Interpolation.values()) {
                    Component label=Component.literal(value==preset?"● ":"").append(tr("interpolation_"+value.name().toLowerCase(Locale.ROOT)));
                    addRenderableWidget(Button.builder(label,b->{preset=value;curve=Curve.preset(value);rebuildWidgets();})
                        .bounds(left,y+128+value.ordinal()*26,300,20).build());
                }
                validInput=true;break;
            case EQUATION:
                equationField=new EditBox(font,left,y+152,300,20,tr("curve_equation"));equationField.setMaxLength(128);
                equationField.setValue(equationDraft);equationField.setTooltip(tr("curve_equation_help"));
                equationField.setResponder(value->{equationDraft=value;updateDraft();});addRenderableWidget(equationField);updateDraft();break;
            case VISUAL:
                button(left,y+128,146,"curve_handle_1",()->{handle=0;setFocused(null);});
                button(left+154,y+128,146,"curve_handle_2",()->{handle=1;setFocused(null);});
                float[] values={visualDraft.x1(),visualDraft.y1(),visualDraft.x2(),visualDraft.y2()};
                for(int n=0;n<4;n++) {
                    EditBox field=new EditBox(font,left+24+n%2*154,y+166+n/2*32,122,20,Component.literal(new String[]{"X1","Y1","X2","Y2"}[n]));
                    field.setMaxLength(12);field.setValue(String.format(Locale.ROOT,"%.4f",values[n]));pointFields.add(field);addRenderableWidget(field);
                    field.setResponder(value->{updateDraft();});
                }
                button(left,y+300,300,"curve_reset",()->{curve=visualDraft=Curve.visual(.42f,0,.58f,1);rebuildWidgets();});
                validInput=true;break;
        }
        Button rotation=addRenderableWidget(Button.builder(tr(shortestRotation?"short_arc":"long_arc"),b->{
            shortestRotation=!shortestRotation;rotationOverride=shortestRotation;b.setMessage(tr(shortestRotation?"short_arc":"long_arc"));
        }).bounds(left,y+334,300,20).build());rotation.setTooltip(tr("curve_rotation_help"));
        button(left,y+462,146,"curve_apply",this::finish);button(left+154,y+462,146,"curve_cancel",this::onClose);
    }
    private void switchMode(CurveMode mode) {
        if(mode==curve.mode())return;
        curve=mode==CurveMode.PRESET?Curve.preset(preset):mode==CurveMode.EQUATION?Curve.equation("t"):visualDraft;
        rebuildWidgets();
    }
    private void updateDraft() {
        if(refreshing)return;
        if(curve.mode()==CurveMode.EQUATION&&equationField!=null)equationDraft=equationField.getValue();
        try {
            if(curve.mode()==CurveMode.EQUATION)curve=Curve.equation(equationDraft);
            else if(curve.mode()==CurveMode.VISUAL)curve=Curve.visual(Float.parseFloat(pointFields.get(0).getValue()),Float.parseFloat(pointFields.get(1).getValue()),Float.parseFloat(pointFields.get(2).getValue()),Float.parseFloat(pointFields.get(3).getValue()));
            if(curve.mode()==CurveMode.VISUAL)visualDraft=curve;validInput=true;
        } catch(IllegalArgumentException error){validInput=false;}
    }
    private void finish() {updateDraft();if(!validInput)return;mc.displayGuiScreen(parent);apply.accept(curve,rotationOverride);}
    private void button(int left,int top,int width,String key,Runnable action) {addRenderableWidget(Button.builder(tr(key),b->action.run()).bounds(left,top,width,20).build());}
    @Override public void tick(){if(equationField!=null)equationField.tick();for(EditBox field:pointFields)field.tick();}
    @Override public void render(GuiGraphics graphics,int mx,int my,float partial) {
        int mouseX=(int)(mx/uiScale),mouseY=(int)(my/uiScale);
        graphics.drawManaged(()->draw(graphics,mouseX,mouseY,partial));
    }
    private void draw(GuiGraphics g,int mx,int my,float partial) {
        g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,0xFF222C33);g.fill(x,y,x+720,y+500,0xFF303D46);
        g.drawString(font,title,x+20,y+16,TEXT,false);g.drawString(font,font.plainSubstrByWidth(context.getString(),680),x+20,y+38,CYAN,false);
        g.drawWordWrap(font,scope,x+20,y+56,680,AMBER);
        int left=x+40,top=y+128,bottom=top+SIZE;
        g.fill(left,top,left+SIZE+1,bottom+1,0xFF18232A);
        for(int n=0;n<=4;n++){int step=n*SIZE/4;g.fill(left+step,top,left+step+1,bottom+1,0xFF3B4B56);g.fill(left,top+step,left+SIZE+1,top+step+1,0xFF3B4B56);}
        line(g,left,bottom,left+SIZE,top,0xFF50616C);
        if(curve.mode()==CurveMode.VISUAL) {
            int ax=left+Math.round(curve.x1()*SIZE),ay=bottom-Math.round(curve.y1()*SIZE),bx=left+Math.round(curve.x2()*SIZE),by=bottom-Math.round(curve.y2()*SIZE);
            line(g,left,bottom,ax,ay,AMBER);line(g,left+SIZE,top,bx,by,CYAN);g.fill(ax-5,ay-5,ax+6,ay+6,AMBER);g.fill(bx-5,by-5,bx+6,by+6,CYAN);
            int hx=handle==0?ax:bx,hy=handle==0?ay:by;g.renderOutline(hx-8,hy-8,17,17,TEXT);g.drawString(font,"1",ax+10,ay-4,AMBER,false);g.drawString(font,"2",bx+10,by-4,CYAN,false);
            String[] labels={"X1","Y1","X2","Y2"};for(int n=0;n<4;n++)g.drawString(font,labels[n],x+380+n%2*154,y+172+n/2*32,n<2?AMBER:CYAN,false);
            g.drawWordWrap(font,tr("curve_keyboard_help"),x+380,y+236,300,TEXT);
        } else if(curve.mode()==CurveMode.EQUATION) {g.drawString(font,tr("curve_equation"),x+380,y+132,CYAN,false);g.drawWordWrap(font,tr("curve_equation_help"),x+380,y+188,300,TEXT);}
        int previousX=left,previousY=bottom;
        for(int n=1;n<=SIZE;n++){float value=n==SIZE?1:MathHelper.clamp(curve.apply(n/(float)SIZE),0,1);int nextX=left+n,nextY=bottom-Math.round(value*SIZE);line(g,previousX,previousY,nextX,nextY,TEXT);previousX=nextX;previousY=nextY;}
        g.drawString(font,"0",left-12,bottom-4,TEXT,false);g.drawString(font,"1",left-12,top-4,TEXT,false);g.drawString(font,"0",left-2,bottom+8,TEXT,false);g.drawString(font,"1",left+SIZE-3,bottom+8,TEXT,false);
        g.drawCenteredString(font,tr("curve_time"),left+SIZE/2,bottom+24,CYAN);g.drawString(font,tr("curve_value"),left,top-14,CYAN,false);
        g.drawWordWrap(font,tr("curve_outgoing_help"),x+20,y+430,328,0xFF9FAFB9);g.drawWordWrap(font,tr(validInput?"curve_local_draft":curve.mode()==CurveMode.EQUATION?"curve_invalid":"curve_points_invalid"),x+380,y+410,300,validInput?0xFF9FAFB9:AMBER);
        g.fill(x+20+curve.mode().ordinal()*228,y+109,x+240+curve.mode().ordinal()*228,y+111,CYAN);
        super.render(g,mx,my,partial);g.pose().popPose();
    }
    private static void line(GuiGraphics g,int x1,int y1,int x2,int y2,int color){int steps=Math.max(Math.abs(x2-x1),Math.abs(y2-y1));for(int n=0;n<=steps;n++){float t=steps==0?0:n/(float)steps;g.fill(Math.round(x1+(x2-x1)*t),Math.round(y1+(y2-y1)*t),Math.round(x1+(x2-x1)*t)+1,Math.round(y1+(y2-y1)*t)+1,color);}}
    private void moveHandle(float px,float py) {
        px=MathHelper.clamp(px,0,1);py=MathHelper.clamp(py,0,1);
        curve=visualDraft=handle==0?Curve.visual(Math.min(px,curve.x2()),py,curve.x2(),curve.y2()):Curve.visual(curve.x1(),curve.y1(),Math.max(px,curve.x1()),py);validInput=true;
        refreshing=true;float[] values={curve.x1(),curve.y1(),curve.x2(),curve.y2()};for(int n=0;n<pointFields.size();n++)pointFields.get(n).setValue(String.format(Locale.ROOT,"%.4f",values[n]));refreshing=false;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        mx/=uiScale;my/=uiScale;
        if(button==0&&curve.mode()==CurveMode.VISUAL) {
            double px=(mx-x-40)/SIZE,py=1-(my-y-128)/SIZE;
            if(px>=0&&px<=1&&py>=0&&py<=1){double a=Math.hypot(px-curve.x1(),py-curve.y1()),b=Math.hypot(px-curve.x2(),py-curve.y2());handle=a<=b?0:1;dragging=true;setFocused(null);moveHandle((float)px,(float)py);return true;}
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if(dragging&&button==0){moveHandle((float)(mx/uiScale-x-40)/SIZE,(float)(1-(my/uiScale-y-128)/SIZE));return true;}
        return super.mouseDragged(mx/uiScale,my/uiScale,button,dx/uiScale,dy/uiScale);
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {if(button==0&&dragging){dragging=false;return true;}return super.mouseReleased(mx/uiScale,my/uiScale,button);}
    @Override public void mouseMoved(double mx,double my){super.mouseMoved(mx/uiScale,my/uiScale);}
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==256){onClose();return true;}if(key==257||key==335){finish();return true;}
        if(getFocused() instanceof EditBox&&getFocused().isFocused()&&key!=258)return ((EditBox)getFocused()).keyPressed(key,scan,modifiers);
        if(curve.mode()==CurveMode.VISUAL&&key>=262&&key<=265){float step=(modifiers&1)!=0?.001f:.01f,px=handle==0?curve.x1():curve.x2(),py=handle==0?curve.y1():curve.y2();moveHandle(px+(key==262?step:key==263?-step:0),py+(key==265?step:key==264?-step:0));return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose(){mc.displayGuiScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
