package top.cnpclines.story.client.legacy;

import java.util.function.Consumer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;

public final class EditBox extends Widget {
    private final GuiTextField field;
    private final FontRenderer font;
    private Consumer<String> responder=v->{};
    private String hint="";
    public EditBox(FontRenderer font,int x,int y,int w,int h,String label){super(x,y,w,h);this.font=font;field=new GuiTextField(0,font,x,y,w,h);}
    public void setMaxLength(int n){field.setMaxStringLength(n);}
    public void setValue(String v){field.setText(v);}
    public String getValue(){return field.getText();}
    public void setHint(String h){hint=h;}
    public void setResponder(Consumer<String> c){responder=c;}
    @Override public void setFocused(boolean f){super.setFocused(f);field.setFocused(f);}
    public void tick(){field.updateCursorCounter();}
    @Override protected void renderWidget(Graphics g,int mx,int my,float partial){
        field.setEnabled(active);field.drawTextBox();
        if(getValue().isEmpty()&&!field.isFocused())font.drawString(font.trimStringToWidth(hint,width-8),x+4,y+6,0x777777);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        field.mouseClicked((int)mx,(int)my,button);focused=field.isFocused();return active&&visible&&inside(mx,my);
    }
    private boolean input(char c,int key){String old=getValue();boolean result=field.textboxKeyTyped(c,key);if(!old.equals(getValue()))responder.accept(getValue());return result;}
    @Override public boolean charTyped(char c,int modifiers){return input(c,0);}
    @Override public boolean keyPressed(int key,int scan,int modifiers){return input('\0',key);}
}
