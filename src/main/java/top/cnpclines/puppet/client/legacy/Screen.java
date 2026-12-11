package top.cnpclines.puppet.client.legacy;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Adapts the authoring screens to LWJGL2 input and legacy GuiScreen lifecycle. */
public abstract class Screen extends GuiScreen {
    protected final Font font=new Font();protected final Component title;private final List<Widget> widgets=new ArrayList<>();private Widget focused;
    private double lastX,lastY;private int held=-1;private boolean visible;
    protected Screen(Component title){this.title=title;}
    protected abstract void init();
    @Override public final void initGui(){
        List<String> text=new ArrayList<>();int focus=-1;
        if(visible){resized();for(Widget widget:widgets)if(widget instanceof EditBox){if(widget==focused)focus=text.size();text.add(((EditBox)widget).getValue());}}
        Keyboard.enableRepeatEvents(true);held=-1;rebuildWidgets();visible=true;
        int index=0;for(Widget widget:widgets)if(widget instanceof EditBox&&index<text.size()){((EditBox)widget).setValue(text.get(index));if(index==focus)setFocused(widget);index++;}
    }
    protected void resized(){}
    protected void rebuildWidgets(){widgets.clear();setFocused(null);init();}
    protected <T extends Widget>T addRenderableWidget(T widget){widgets.add(widget);return widget;}
    protected List<Widget> children(){return widgets;}protected Widget getFocused(){return focused;}
    protected void setFocused(Widget value){if(focused!=null)focused.setFocused(false);focused=value;if(value!=null)value.setFocused(true);}
    protected static int actualWidth(){return new ScaledResolution(Minecraft.getMinecraft()).getScaledWidth();}
    protected static int actualHeight(){return new ScaledResolution(Minecraft.getMinecraft()).getScaledHeight();}
    protected static boolean hasShiftDown(){return isShiftKeyDown();}protected static boolean hasControlDown(){return isCtrlKeyDown();}
    public void render(GuiGraphics g,int mx,int my,float partial){for(Widget widget:widgets)widget.render(g,mx,my,partial);for(Widget widget:widgets)widget.renderTooltip(g,font,mx,my);}
    @Override public final void drawScreen(int mx,int my,float partial){render(new GuiGraphics(),mx,my,partial);}
    public boolean mouseClicked(double mx,double my,int button){for(Widget widget:new ArrayList<>(widgets))if(widget.mouseClicked(mx,my,button)){setFocused(widgets.contains(widget)?widget:null);return true;}setFocused(null);return false;}
    public boolean mouseReleased(double mx,double my,int button){return focused!=null&&focused.mouseReleased(mx,my,button);}
    public boolean mouseDragged(double mx,double my,int button,double dx,double dy){return false;}public boolean mouseScrolled(double mx,double my,double amount){return false;}
    public void mouseMoved(double mx,double my){}
    @Override public final void handleMouseInput(){int w=actualWidth(),h=actualHeight();double mx=Mouse.getEventX()*w/(double)mc.displayWidth,my=h-Mouse.getEventY()*h/(double)mc.displayHeight-1;int button=Mouse.getEventButton();
        if(button>=0){if(Mouse.getEventButtonState()){held=button;mouseClicked(mx,my,button);}else{held=-1;mouseReleased(mx,my,button);}}else if(held>=0)mouseDragged(mx,my,held,mx-lastX,my-lastY);else mouseMoved(mx,my);
        int wheel=Mouse.getEventDWheel();if(wheel!=0)mouseScrolled(mx,my,wheel/120.0);lastX=mx;lastY=my;
    }
    @Override public final void keyTyped(char c,int scan){int modifiers=(hasShiftDown()?1:0)|(hasControlDown()?2:0)|(isAltKeyDown()?4:0);if(!keyPressed(key(scan),scan,modifiers)&&c>=32&&focused!=null)focused.charTyped(c,modifiers);}
    public boolean keyPressed(int key,int scan,int modifiers){if(focused!=null&&focused.keyPressed(key,scan,modifiers))return true;if(key==256){onClose();return true;}return false;}
    private static int key(int scan){switch(scan){case 1:return 256;case 28:return 257;case 156:return 335;case 15:return 258;case 14:return 259;case 211:return 261;case 205:return 262;case 203:return 263;case 208:return 264;case 200:return 265;case 199:return 268;case 57:return 32;default:String name=Keyboard.getKeyName(scan);return name!=null&&name.length()==1?name.charAt(0):scan+512;}}
    public void tick(){}@Override public final void updateScreen(){tick();}public void removed(){}
    @Override public final void onGuiClosed(){held=-1;visible=false;removed();Keyboard.enableRepeatEvents(false);}
    public void onClose(){mc.displayGuiScreen(null);}public boolean isPauseScreen(){return false;}@Override public final boolean doesGuiPauseGame(){return isPauseScreen();}
}
