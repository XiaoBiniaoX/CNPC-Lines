package top.cnpclines.story.client;

/** Native GuiGraphics scissors use screen coordinates, while the embedded form uses local ones. */
public final class StoryClip {
    public record Viewport(float x,float y,float scale) {
        public double localX(double screenX){return (screenX-x)/scale;}
        public double localY(double screenY){return (screenY-y)/scale;}
        public int clipLeft(int value){return (int)Math.floor(x+value*scale);}
        public int clipTop(int value){return (int)Math.floor(y+value*scale);}
        public int clipRight(int value){return (int)Math.ceil(x+value*scale);}
        public int clipBottom(int value){return (int)Math.ceil(y+value*scale);}
    }
    public static final ThreadLocal<Viewport> CURRENT=new ThreadLocal<>();
    private StoryClip() {}
}
