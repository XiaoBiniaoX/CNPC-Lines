package top.cnpclines.puppet.client.legacy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import top.cnpclines.puppet.client.PuppetMesh;
import top.cnpclines.puppet.math.org.joml.Matrix4f;

/** Immediate legacy renderer. Scissor bounds use actual GUI coordinates. */
public final class GuiGraphics {
    private final Pose pose=new Pose();
    public Pose pose(){return pose;}
    public void flush(){}
    public void drawManaged(Runnable draw){draw.run();}
    public void fill(int x,int y,int ex,int ey,int color){Gui.drawRect(x,y,ex,ey,color);}
    public void renderOutline(int x,int y,int w,int h,int color){fill(x,y,x+w,y+1,color);fill(x,y+h-1,x+w,y+h,color);fill(x,y,x+1,y+h,color);fill(x+w-1,y,x+w,y+h,color);}
    public void drawString(Font font,Object text,int x,int y,int color,boolean shadow){font.nativeFont().drawString(text.toString(),x,y,color,shadow);}
    public void drawCenteredString(Font font,Object text,int x,int y,int color){drawString(font,text,x-font.width(text.toString())/2,y,color,true);}
    public void drawWordWrap(Font font,Component text,int x,int y,int width,int color){for(String line:font.split(text,width)){drawString(font,line,x,y,color,false);y+=9;}}
    public void renderTooltip(Font font,Component text,int x,int y){java.util.List<String> lines=font.split(text,260);int w=0;for(String line:lines)w=Math.max(w,font.width(line));fill(x+8,y-6,x+18+w,y+lines.size()*10,0xF018232A);int top=y;for(String line:lines){drawString(font,line,x+13,top,0xFFE5EBEF,false);top+=10;}}
    public void enableScissor(int x,int y,int ex,int ey){Minecraft mc=Minecraft.getMinecraft();int factor=new ScaledResolution(mc).getScaleFactor();GL11.glEnable(GL11.GL_SCISSOR_TEST);GL11.glScissor(x*factor,mc.displayHeight-ey*factor,Math.max(0,(ex-x)*factor),Math.max(0,(ey-y)*factor));}
    public void disableScissor(){GL11.glDisable(GL11.GL_SCISSOR_TEST);}
    public void line(float[] a,float[] b,int color,int thickness){
        float dx=b[0]-a[0],dy=b[1]-a[1],length=(float)Math.hypot(dx,dy);if(length<.001f)return;float nx=-dy/length*thickness/2,ny=dx/length*thickness/2;
        GlStateManager.disableTexture2D();GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);BufferBuilder out=Tessellator.getInstance().getBuffer();out.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_COLOR);int r=color>>16&255,g=color>>8&255,bv=color&255,alpha=color>>>24;
        out.pos(a[0]+nx,a[1]+ny,0).color(r,g,bv,alpha).endVertex();out.pos(b[0]+nx,b[1]+ny,0).color(r,g,bv,alpha).endVertex();out.pos(b[0]-nx,b[1]-ny,0).color(r,g,bv,alpha).endVertex();out.pos(a[0]-nx,a[1]-ny,0).color(r,g,bv,alpha).endVertex();Tessellator.getInstance().draw();GlStateManager.enableTexture2D();
    }
    public static final class Pose {
        public void pushPose(){GlStateManager.pushMatrix();}public void popPose(){GlStateManager.popMatrix();}
        public void translate(double x,double y,double z){GlStateManager.translate(x,y,z);}public void scale(float x,float y,float z){GlStateManager.scale(x,y,z);}
        public Pose last(){return this;}public Matrix4f pose(){return PuppetMesh.currentMatrix();}
    }
}
