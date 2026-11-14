package top.cnpclines.story.client.legacy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** The old renderer has an immediate matrix stack; scissor coordinates remain screen based. */
public final class Graphics {
    private final Pose pose=new Pose();
    public Pose pose(){return pose;}
    public void flush(){}
    public void fill(int x,int y,int ex,int ey,int color){Gui.drawRect(x,y,ex,ey,color);}
    public void renderOutline(int x,int y,int w,int h,int color){fill(x,y,x+w,y+1,color);fill(x,y+h-1,x+w,y+h,color);fill(x,y,x+1,y+h,color);fill(x+w-1,y,x+w,y+h,color);}
    public void drawString(FontRenderer font,String s,int x,int y,int color,boolean shadow){font.drawString(s,x,y,color,shadow);}
    public void renderItem(ItemStack stack,int x,int y){net.minecraft.client.renderer.RenderHelper.enableGUIStandardItemLighting();Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(stack,x,y);net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();}
    public void enableScissor(int x,int y,int ex,int ey){
        Minecraft mc=Minecraft.getMinecraft();int factor=new ScaledResolution(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);GL11.glScissor(x*factor,mc.displayHeight-ey*factor,Math.max(0,(ex-x)*factor),Math.max(0,(ey-y)*factor));
    }
    public void disableScissor(){GL11.glDisable(GL11.GL_SCISSOR_TEST);}
    public static final class Pose {
        public void pushPose(){GlStateManager.pushMatrix();}
        public void popPose(){GlStateManager.popMatrix();}
        public void translate(double x,double y,double z){GlStateManager.translate(x,y,z);}
        public void scale(float x,float y,float z){GlStateManager.scale(x,y,z);}
    }
}
