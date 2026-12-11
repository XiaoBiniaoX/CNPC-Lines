package top.cnpclines.puppet.client.legacy;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiTextField;

public class EditBox extends Widget {
    private final GuiTextField field;private final Font font;private Component hint=Component.literal("");private Consumer<String> responder=value->{};
    public EditBox(Font font,int x,int y,int w,int h,Component label){super(x,y,w,h);this.font=font;field=new GuiTextField(0,font.nativeFont(),x,y,w,h);field.setCanLoseFocus(false);}
    public void setMaxLength(int max){field.setMaxStringLength(max);}public String getValue(){return field.getText();}
    public void setValue(String text){field.setText(text);}public void setHint(Component value){hint=value;}
    public void setResponder(Consumer<String> action){responder=action;}public void tick(){field.updateCursorCounter();}
    public void setEditable(boolean value){field.setEnabled(value);}
    @Override public void setFocused(boolean value){super.setFocused(value);field.setFocused(value);}
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){field.drawTextBox();if(getValue().isEmpty()&&!focused)g.drawString(font,hint,x+4,y+5,0xFF777777,false);}
    @Override public boolean mouseClicked(double mx,double my,int button){if(!active||!isMouseOver(mx,my))return false;setFocused(true);field.mouseClicked((int)mx,(int)my,button);return true;}
    private boolean input(char c,int key){String previous=getValue();boolean handled=field.textboxKeyTyped(c,key);if(!previous.equals(getValue()))responder.accept(getValue());return handled;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){return input('\0',scan);}
    @Override public boolean charTyped(char value,int modifiers){return input(value,0);}
}
