package top.cnpclines.story.client.legacy;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/** Use the legacy Minecraft button skin for the outer workbench controls. */
public class Button extends Widget {
    private final GuiButton nativeButton;
    private final Consumer<Button> action;
    private String message;
    public Button(int x,int y,int w,int h,String label,Consumer<Button> action){
        super(x,y,w,h);message=label;this.action=action;nativeButton=new GuiButton(0,x,y,w,h,label);
    }
    public String getMessage(){return message;}
    public void setMessage(String label){message=label;}
    @Override protected void renderWidget(Graphics g,int mx,int my,float partial){
        nativeButton.displayString=message;nativeButton.enabled=active;
        nativeButton.drawButton(Minecraft.getMinecraft(),mx,my,partial);
        if(focused)g.renderOutline(x,y,width,height,0xFFE8D09D);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(!visible||!active||button!=0||!inside(mx,my))return false;
        nativeButton.playPressSound(Minecraft.getMinecraft().getSoundHandler());action.accept(this);return true;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(active&&focused&&(key==28||key==57)){action.accept(this);return true;}return false;}
}
