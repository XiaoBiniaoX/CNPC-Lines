package top.cnpclines.puppet.client.legacy;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

public class Button extends Widget {
    private Component message;private final Consumer<Button> action;private final GuiButton nativeButton;
    public Button(Builder builder){super(builder.x,builder.y,builder.w,builder.h);message=builder.label;action=builder.action;nativeButton=new GuiButton(0,x,y,width,height,message.getString());setTooltip(builder.tooltip);}
    public Component getMessage(){return message;}public void setMessage(Component text){message=text;}
    public static Builder builder(Component text,Consumer<Button> action){return new Builder(text,action);}
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){nativeButton.displayString=message.getString();nativeButton.enabled=active;nativeButton.drawButton(Minecraft.getMinecraft(),mx,my,partial);}
    public void renderString(GuiGraphics g,Font font,int color){g.drawCenteredString(font,message,x+width/2,y+(height-8)/2,color);}
    @Override public boolean mouseClicked(double mx,double my,int button){if(!active||!isMouseOver(mx,my)||button!=0)return false;nativeButton.playPressSound(Minecraft.getMinecraft().getSoundHandler());action.accept(this);return true;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(active&&focused&&(key==257||key==32)){action.accept(this);return true;}return false;}
    public static final class Builder {
        private final Component label;private final Consumer<Button> action;private int x,y,w,h;private Component tooltip;
        Builder(Component label,Consumer<Button> action){this.label=label;this.action=action;}
        public Builder bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        public Builder tooltip(Component tooltip){this.tooltip=tooltip;return this;}public Button build(){return new Button(this);}
    }
}
