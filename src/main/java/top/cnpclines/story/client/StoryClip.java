package top.cnpclines.story.client;

/** Native GuiGraphics scissors use screen coordinates, while the embedded form uses local ones. */
public final class StoryClip {
    public record Viewport(float x,float y,float scale) {
        public double localX(double screenX){return (screenX-x)/scale;}
        public double localY(double screenY){return (screenY-y)/scale;}
    }
    public static final ThreadLocal<Viewport> CURRENT=new ThreadLocal<>();
    private StoryClip() {}
}
