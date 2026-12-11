package top.cnpclines.puppet.client.legacy;

public abstract class Widget {
    protected int x,y,width,height;protected boolean focused,hovered;
    public boolean active=true,visible=true;
    private Component tooltip;
    protected Widget(int x,int y,int w,int h){this.x=x;this.y=y;width=w;height=h;}
    public int getX(){return x;}public int getY(){return y;}public int getWidth(){return width;}public int getHeight(){return height;}
    public boolean isFocused(){return focused;}public void setFocused(boolean value){focused=value;}
    public boolean isMouseOver(double mx,double my){return visible&&mx>=x&&my>=y&&mx<x+width&&my<y+height;}
    public boolean isHoveredOrFocused(){return hovered||focused;}
    public void setTooltip(Component text){tooltip=text;}
    public void render(GuiGraphics g,int mx,int my,float partial){hovered=isMouseOver(mx,my);if(visible)renderWidget(g,mx,my,partial);}
    protected abstract void renderWidget(GuiGraphics g,int mx,int my,float partial);
    public void renderTooltip(GuiGraphics g,Font font,int mx,int my){if(hovered&&tooltip!=null)g.renderTooltip(font,tooltip,mx,my);}
    public boolean mouseClicked(double mx,double my,int button){return false;}public boolean mouseReleased(double mx,double my,int button){return false;}
    public boolean keyPressed(int key,int scan,int modifiers){return false;}public boolean charTyped(char value,int modifiers){return false;}
}
