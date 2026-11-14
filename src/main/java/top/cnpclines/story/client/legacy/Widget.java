package top.cnpclines.story.client.legacy;

/** Coordinates are in the completed workbench's 900 by 500 design space. */
public abstract class Widget {
    public boolean active=true,visible=true;
    protected int x,y,width,height;
    protected boolean focused,hovered;
    protected String tooltip="";
    protected Widget(int x,int y,int w,int h){this.x=x;this.y=y;width=w;height=h;}
    public int getX(){return x;} public int getY(){return y;}
    public int getWidth(){return width;} public int getHeight(){return height;}
    public void setFocused(boolean f){focused=f;}
    public boolean isHoveredOrFocused(){return hovered||focused;}
    public void setTooltip(String text){tooltip=text;}
    public String tooltip(){return tooltip;}
    public boolean hoveredAt(int mx,int my){return visible&&inside(mx,my);}
    public void render(Graphics g,int mx,int my,float partial){if(visible){hovered=inside(mx,my);renderWidget(g,mx,my,partial);}}
    protected abstract void renderWidget(Graphics g,int mx,int my,float partial);
    protected boolean inside(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    public boolean mouseClicked(double mx,double my,int button){return false;}
    public boolean mouseDragged(double mx,double my,int button,double dx,double dy){return false;}
    public boolean mouseReleased(double mx,double my,int button){return false;}
    public boolean charTyped(char c,int modifiers){return false;}
    public boolean keyPressed(int key,int scan,int modifiers){return false;}
}
