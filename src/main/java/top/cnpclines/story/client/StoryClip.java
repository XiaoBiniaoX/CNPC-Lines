package top.cnpclines.story.client;

/** Native GuiGraphics scissors use screen coordinates, while the embedded form uses local ones. */
public final class StoryClip {
    public static final class Viewport {
public final float x; public final float y; public final float scale;
public Viewport(float x,float y,float scale) {this.x=x;this.y=y;this.scale=scale;}
public float x(){return x;} public float y(){return y;} public float scale(){return scale;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Viewport))return false;Viewport other=(Viewport)obj;return this.x==other.x && this.y==other.y && this.scale==other.scale;}
@Override public int hashCode(){return java.util.Objects.hash(x,y,scale);}
        public double localX(double screenX){return (screenX-x)/scale;}
        public double localY(double screenY){return (screenY-y)/scale;}
    }
    public static final ThreadLocal<Viewport> CURRENT=new ThreadLocal<>();
    public static final ThreadLocal<Integer> WHEEL=new ThreadLocal<>();
    public static int nativeWheel(){
        if(CURRENT.get()==null)return org.lwjgl.input.Mouse.getDWheel();
        Integer delta=WHEEL.get();WHEEL.remove();return delta==null?0:delta;
    }
    private StoryClip() {}
}
