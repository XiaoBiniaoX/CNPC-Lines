package top.cnpclines.puppet.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import top.cnpclines.puppet.PuppetAnimation.Curve;
import top.cnpclines.puppet.PuppetAnimation.CurveMode;
import top.cnpclines.puppet.PuppetAnimation.Interpolation;

/** All edits are a local draft until Apply; leaving the page changes no keys. */
public final class PuppetCurveScreen extends Screen {
    private static final int TEXT=0xFFE5EBEF,CYAN=0xFF73CBD1,AMBER=0xFFE5B766,SIZE=280;
    private final Screen parent;
    private final BiConsumer<Curve,Boolean> apply;
    private final Component context,scope;
    private Curve curve,visualDraft;
    private Interpolation preset;
    private String equationDraft;
    private String[] pointDrafts;
    private EditBox equationField;
    private final List<EditBox> pointFields=new ArrayList<>();
    private CurveGraph graph;
    private Button applyButton,firstHandle,secondHandle;
    private int x,y,handle;
    private int previewTick;
    private boolean dragging,refreshing,validInput=true,shortestRotation,previewPlaying=true;
    private Boolean rotationOverride;
    private float uiScale=1;

    public PuppetCurveScreen(Screen parent,Curve initial,boolean shortArc,Component context,Component scope,BiConsumer<Curve,Boolean> apply) {
        super(tr("curve_editor"));this.parent=parent;this.curve=initial;this.apply=apply;this.context=context;this.scope=scope;
        shortestRotation=shortArc;preset=initial.preset();equationDraft=initial.equation();
        visualDraft=initial.mode()==CurveMode.VISUAL?initial:Curve.visual(.42f,0,.58f,1);
        pointDrafts=new String[]{Float.toString(visualDraft.x1()*100),Float.toString(visualDraft.y1()*100),
            Float.toString(visualDraft.x2()*100),Float.toString(visualDraft.y2()*100)};
    }
    private static Component tr(String key){return Component.translatable("cnpclines.puppet."+key);}
    @Override protected void init() {
        int actualWidth=minecraft.getWindow().getGuiScaledWidth(),actualHeight=minecraft.getWindow().getGuiScaledHeight();
        uiScale=Math.min(1,Math.min(actualWidth/760f,actualHeight/540f));
        width=(int)Math.ceil(actualWidth/uiScale);height=(int)Math.ceil(actualHeight/uiScale);
        x=(width-720)/2;y=(height-500)/2;dragging=false;setDragging(false);
        equationField=null;pointFields.clear();firstHandle=secondHandle=null;
        for(var mode:CurveMode.values()) {
            var tab=addRenderableWidget(Button.builder(tr("curve_mode_"+mode.name().toLowerCase(Locale.ROOT)),b->switchMode(mode))
                .bounds(x+20+mode.ordinal()*228,y+88,220,20).build());
            tab.setTooltip(Tooltip.create(tr("curve_mode_help")));
        }
        graph=addRenderableWidget(new CurveGraph());
        int left=x+380;
        switch(curve.mode()) {
            case PRESET -> {
                for(var value:Interpolation.values()) {
                    var choice=addRenderableWidget(Button.builder(tr("interpolation_"+value.name().toLowerCase(Locale.ROOT)),b->selectPreset(value))
                        .bounds(left,y+128+value.ordinal()*36,300,20).build());
                    choice.setTooltip(Tooltip.create(tr("curve_preset_"+value.name().toLowerCase(Locale.ROOT)+"_help")));
                }
                validInput=true;
            }
            case EQUATION -> {
                equationField=new EditBox(font,left,y+152,300,20,tr("curve_equation"));equationField.setMaxLength(128);
                equationField.setValue(equationDraft);equationField.setTooltip(Tooltip.create(tr("curve_equation_help")));
                equationField.setResponder(value->{equationDraft=value;updateDraft();});addRenderableWidget(equationField);
            }
            case VISUAL -> {
                firstHandle=button(left,y+128,146,"curve_handle_1",()->handle=0);
                secondHandle=button(left+154,y+128,146,"curve_handle_2",()->handle=1);
                for(int n=0;n<4;n++) {
                    final int index=n;
                    var field=new EditBox(font,left+60+n/2*154,y+166+n%2*32,86,20,
                        tr(n<2?"curve_handle_1":"curve_handle_2").copy().append(" · ").append(tr(n%2==0?"curve_time_percent":"curve_value_percent")));
                    field.setMaxLength(12);field.setValue(pointDrafts[n]);pointFields.add(field);addRenderableWidget(field);
                    field.setTooltip(Tooltip.create(tr(n%2==0?"curve_time_help":"curve_value_help")));
                    field.setResponder(value->{pointDrafts[index]=value;updateDraft();});
                }
                button(left,y+300,300,"curve_reset",()->setVisual(Curve.visual(.42f,0,.58f,1)));
            }
        }
        var rotation=addRenderableWidget(Button.builder(tr(shortestRotation?"short_arc":"long_arc"),b->{
            shortestRotation=!shortestRotation;rotationOverride=shortestRotation;b.setMessage(tr(shortestRotation?"short_arc":"long_arc"));
        }).bounds(left,y+334,300,20).build());
        rotation.setTooltip(Tooltip.create(tr("curve_rotation_help")));
        addRenderableWidget(Button.builder(tr(previewPlaying?"curve_preview_pause":"curve_preview_play"),b->{
            previewPlaying=!previewPlaying;b.setMessage(tr(previewPlaying?"curve_preview_pause":"curve_preview_play"));
        }).bounds(left,y+424,78,20).build()).setTooltip(Tooltip.create(tr("curve_preview_help")));
        applyButton=button(left,y+462,146,"curve_apply",this::finish);
        applyButton.setTooltip(Tooltip.create(tr("curve_apply_help")));
        button(left+154,y+462,146,"curve_cancel",this::onClose);
        updateDraft();setInitialFocus(equationField!=null?equationField:graph);
    }
    private void selectPreset(Interpolation value) {
        preset=value;curve=Curve.preset(value);updateDraft();
    }
    private void switchMode(CurveMode mode) {
        if(mode==curve.mode())return;
        curve=switch(mode){case PRESET->Curve.preset(preset);case EQUATION->Curve.equation("t");case VISUAL->visualDraft;};
        rebuildWidgets();
    }
    private void updateDraft() {
        if(refreshing)return;
        try {
            curve=switch(curve.mode()) {
                case EQUATION -> Curve.equation(equationDraft);
                case VISUAL -> Curve.visual(Float.parseFloat(pointFields.get(0).getValue())/100,Float.parseFloat(pointFields.get(1).getValue())/100,
                    Float.parseFloat(pointFields.get(2).getValue())/100,Float.parseFloat(pointFields.get(3).getValue())/100);
                case PRESET -> curve;
            };
            if(curve.mode()==CurveMode.VISUAL)visualDraft=curve;
            validInput=true;
        } catch(IllegalArgumentException error){validInput=false;}
        if(applyButton!=null)applyButton.active=validInput;
    }
    private void finish() {
        if(!validInput)return;
        minecraft.setScreen(parent);apply.accept(curve,rotationOverride);
    }
    private Button button(int left,int top,int width,String key,Runnable action) {
        return addRenderableWidget(Button.builder(tr(key),b->action.run()).bounds(left,top,width,20).build());
    }
    @Override public void tick(){if(equationField!=null)equationField.tick();pointFields.forEach(EditBox::tick);if(previewPlaying)previewTick=(previewTick+1)%80;}
    @Override protected void repositionElements() {
        var focused=getFocused();int index=pointFields.indexOf(focused);
        int cursor=focused instanceof EditBox field?field.getCursorPosition():0;
        // Screen rebuilds on resize. Keep unfinished text and restore its caret.
        super.repositionElements();
        EditBox restored=index>=0?pointFields.get(index):focused instanceof EditBox?equationField:null;
        if(restored!=null){setFocused(restored);restored.moveCursorTo(cursor);}
    }
    @Override public void render(GuiGraphics graphics,int mx,int my,float partial) {
        int mouseX=(int)(mx/uiScale),mouseY=(int)(my/uiScale);
        graphics.drawManaged(()->draw(graphics,mouseX,mouseY,partial));
    }
    private void draw(GuiGraphics g,int mx,int my,float partial) {
        g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        g.fill(0,0,width,height,0xFF222C33);g.fill(x,y,x+720,y+500,0xFF303D46);
        g.drawString(font,title,x+20,y+16,TEXT,false);
        g.drawString(font,font.plainSubstrByWidth(context.getString(),680),x+20,y+38,CYAN,false);
        g.drawWordWrap(font,scope,x+20,y+56,680,AMBER);
        if(curve.mode()==CurveMode.VISUAL) {
            for(int n=0;n<4;n++)g.drawString(font,tr(n%2==0?"curve_time_percent":"curve_value_percent"),
                x+384+n/2*154,y+172+n%2*32,n<2?AMBER:CYAN,false);
            g.drawWordWrap(font,tr("curve_keyboard_help"),x+380,y+236,300,TEXT);
        } else if(curve.mode()==CurveMode.EQUATION) {
            g.drawString(font,tr("curve_equation"),x+380,y+132,CYAN,false);
            g.drawWordWrap(font,tr("curve_equation_help"),x+380,y+188,300,TEXT);
        } else {
            for(var value:Interpolation.values())g.drawString(font,
                font.plainSubstrByWidth(tr("curve_preset_"+value.name().toLowerCase(Locale.ROOT)+"_help").getString(),298),
                x+382,y+151+value.ordinal()*36,0xFF9FAFB9,false);
        }
        g.drawWordWrap(font,tr("curve_outgoing_help"),x+20,y+462,328,0xFF9FAFB9);
        g.drawWordWrap(font,tr(validInput?"curve_local_draft":curve.mode()==CurveMode.EQUATION?"curve_invalid":"curve_points_invalid"),x+380,y+368,300,validInput?0xFF9FAFB9:AMBER);
        float time=Mth.clamp(previewTick/60f,0,1),value=curve.apply(time);
        g.drawString(font,Component.translatable("cnpclines.puppet.curve_preview_position",Math.round(time*100),Math.round(value*100)),x+380,y+408,CYAN,false);
        int rail=x+474,end=x+674,marker=rail+Math.round(Mth.clamp(value,0,1)*200);
        g.fill(rail,y+433,end+1,y+435,0xFF50616C);
        g.fill(rail,y+429,rail+1,y+439,TEXT);g.fill(end,y+429,end+1,y+439,TEXT);
        int linear=rail+Math.round(time*200);g.fill(linear-1,y+440,linear+2,y+443,0xFF9FAFB9);
        g.fill(marker-4,y+430,marker+5,y+438,CYAN);
        g.fill(x+20+curve.mode().ordinal()*228,y+109,x+240+curve.mode().ordinal()*228,y+111,CYAN);
        super.render(g,mx,my,partial);
        if(curve.mode()==CurveMode.PRESET)g.renderOutline(x+379,y+127+preset.ordinal()*36,302,22,CYAN);
        if(curve.mode()==CurveMode.VISUAL)g.renderOutline(x+379+handle*154,y+127,148,22,handle==0?AMBER:CYAN);
        g.pose().popPose();
    }
    private void drawGraph(GuiGraphics g) {
        int left=x+40,top=y+128,bottom=top+SIZE;
        g.fill(left,top,left+SIZE+1,bottom+1,0xFF18232A);
        for(int n=0;n<=4;n++) {
            int step=n*SIZE/4;
            g.fill(left+step,top,left+step+1,bottom+1,0xFF3B4B56);
            g.fill(left,top+step,left+SIZE+1,top+step+1,0xFF3B4B56);
        }
        line(g,left,bottom,left+SIZE,top,0xFF50616C);
        if(curve.mode()==CurveMode.VISUAL) {
            int ax=left+Math.round(curve.x1()*SIZE),ay=bottom-Math.round(curve.y1()*SIZE);
            int bx=left+Math.round(curve.x2()*SIZE),by=bottom-Math.round(curve.y2()*SIZE);
            line(g,left,bottom,ax,ay,AMBER);line(g,left+SIZE,top,bx,by,CYAN);
            g.fill(ax-6,ay-6,ax+7,ay+7,AMBER);g.fill(bx-6,by-6,bx+7,by+7,CYAN);
            int hx=handle==0?ax:bx,hy=handle==0?ay:by;g.renderOutline(hx-9,hy-9,19,19,TEXT);
            g.drawString(font,"1",ax+11,ay-4,AMBER,false);g.drawString(font,"2",bx+11,by-4,CYAN,false);
        }
        int previousX=left,previousY=bottom;
        for(int n=1;n<=SIZE;n++) {
            // Equations may overshoot; bound preview geometry without altering the authored curve.
            int nextX=left+n,nextY=bottom-Math.round((n==SIZE?1:Mth.clamp(curve.apply(n/(float)SIZE),0,1))*SIZE);
            line(g,previousX,previousY,nextX,nextY,TEXT);previousX=nextX;previousY=nextY;
        }
        float time=Mth.clamp(previewTick/60f,0,1),value=Mth.clamp(curve.apply(time),0,1);
        int px=left+Math.round(time*SIZE),py=bottom-Math.round(value*SIZE);
        g.fill(px,bottom-SIZE,px+1,bottom+1,0xFF43656D);g.fill(left,py,left+SIZE+1,py+1,0xFF43656D);
        g.fill(px-3,py-3,px+4,py+4,CYAN);
        g.drawString(font,"0",left-12,bottom-4,TEXT,false);g.drawString(font,"100%",left-30,top-4,TEXT,false);
        g.drawString(font,"0",left-2,bottom+8,TEXT,false);g.drawString(font,"100%",left+SIZE-24,bottom+8,TEXT,false);
        g.drawCenteredString(font,tr("curve_time"),left+SIZE/2,bottom+24,CYAN);
        g.drawString(font,tr("curve_value"),left,top-14,CYAN,false);
        if(graph.isFocused())g.renderOutline(left-3,top-3,SIZE+7,SIZE+7,CYAN);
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
        setVisual(handle==0?Curve.visual(Math.min(px,curve.x2()),py,curve.x2(),curve.y2()):Curve.visual(curve.x1(),curve.y1(),Math.max(px,curve.x1()),py));
    }
    private void setVisual(Curve value) {
        curve=visualDraft=value;
        validInput=true;refreshing=true;
        float[] values={curve.x1(),curve.y1(),curve.x2(),curve.y2()};
        for(int n=0;n<4;n++) {
            pointDrafts[n]=String.format(Locale.ROOT,"%.2f",values[n]*100);
            pointFields.get(n).setValue(pointDrafts[n]);
        }
        refreshing=false;applyButton.active=true;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        var previousGraph=graph;
        boolean consumed=super.mouseClicked(mx/uiScale,my/uiScale,button);
        // Native click dispatch focuses the clicked tab after its callback rebuilt the page.
        if(graph!=previousGraph){setFocused(equationField!=null?equationField:graph);setDragging(false);}
        int index=pointFields.indexOf(getFocused());if(index>=0)handle=index/2;
        return consumed;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        return super.mouseDragged(mx/uiScale,my/uiScale,button,dx/uiScale,dy/uiScale);
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {
        if(dragging){if(button!=0)return false;dragging=false;setDragging(false);return true;}
        return super.mouseReleased(mx/uiScale,my/uiScale,button);
    }
    @Override public void mouseMoved(double mx,double my){super.mouseMoved(mx/uiScale,my/uiScale);}
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if((key==257||key==335)&&(modifiers&2)!=0){finish();return true;}
        if(getFocused() instanceof EditBox field&&field.isFocused()&&key!=258) {
            int index=pointFields.indexOf(field);if(index>=0)handle=index/2;
            if(key==256){setFocused(graph);return true;}
            if(key==257||key==335){updateDraft();return true;}
            return field.keyPressed(key,scan,modifiers);
        }
        if(curve.mode()==CurveMode.VISUAL&&(getFocused()==firstHandle||getFocused()==secondHandle)&&graph.keyPressed(key,scan,modifiers))return true;
        return super.keyPressed(key,scan,modifiers);
    }
    private final class CurveGraph extends AbstractWidget {
        CurveGraph(){super(PuppetCurveScreen.this.x+24,PuppetCurveScreen.this.y+112,SIZE+32,SIZE+32,tr("curve_visual_help"));}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){drawGraph(g);}
        @Override protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE,tr("curve_editor"));
            output.add(NarratedElementType.USAGE,tr("curve_keyboard_help"));
        }
        @Override public boolean mouseClicked(double mx,double my,int button) {
            if(button!=0)return false;
            double px=(mx-PuppetCurveScreen.this.x-40)/SIZE,py=1-(my-PuppetCurveScreen.this.y-128)/SIZE;
            boolean inside=px>=0&&px<=1&&py>=0&&py<=1;
            if(curve.mode()!=CurveMode.VISUAL)return inside;
            double a=Math.hypot(px-curve.x1(),py-curve.y1()),b=Math.hypot(px-curve.x2(),py-curve.y2());
            if(Math.min(a,b)*SIZE<=16){if(a!=b)handle=a<b?0:1;dragging=true;return true;}
            if(inside){dragging=true;moveHandle((float)px,(float)py);return true;}
            return false;
        }
        @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
            if(!dragging||button!=0)return false;
            moveHandle((float)((mx-PuppetCurveScreen.this.x-40)/SIZE),(float)(1-(my-PuppetCurveScreen.this.y-128)/SIZE));return true;
        }
        @Override public boolean keyPressed(int key,int scan,int modifiers) {
            if(curve.mode()!=CurveMode.VISUAL)return false;
            if(key==49||key==50){handle=key-49;return true;}
            if(key>=262&&key<=265) {
                float step=(modifiers&1)!=0?.001f:.01f,px=handle==0?curve.x1():curve.x2(),py=handle==0?curve.y1():curve.y2();
                moveHandle(px+(key==262?step:key==263?-step:0),py+(key==265?step:key==264?-step:0));return true;
            }
            return false;
        }
    }
    @Override public void removed(){dragging=false;setDragging(false);}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
