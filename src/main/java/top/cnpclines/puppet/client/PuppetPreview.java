package top.cnpclines.puppet.client;

import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.RenderManager;
import noppes.npcs.entity.EntityCustomNpc;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Quaternionf;

/** Renders the same entity path into the authoring viewport, with GL and manager state restored. */
final class PuppetPreview {
    static void render(int scale,Quaternionf rotation,EntityCustomNpc npc){
        RenderManager manager=Minecraft.getMinecraft().getRenderManager();float view=manager.playerViewY;boolean shadow=manager.isRenderShadow();
        boolean lighting=GL11.glIsEnabled(GL11.GL_LIGHTING),material=GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL),rescale=GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),depthWrite=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK),blend=GL11.glIsEnabled(GL11.GL_BLEND),alpha=GL11.glIsEnabled(GL11.GL_ALPHA_TEST),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean[] lights=new boolean[8];for(int n=0;n<lights.length;n++)lights[n]=GL11.glIsEnabled(GL11.GL_LIGHT0+n);
        int depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC),alphaFunc=GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC),shade=GL11.glGetInteger(GL11.GL_SHADE_MODEL);
        int face=GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_FACE),mode=GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_PARAMETER);
        int src=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dst=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),srcAlpha=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstAlpha=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        float alphaRef=GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF),lightX=OpenGlHelper.lastBrightnessX,lightY=OpenGlHelper.lastBrightnessY;
        FloatBuffer color=BufferUtils.createFloatBuffer(16);GL11.glGetFloat(GL11.GL_CURRENT_COLOR,color);
        int active=GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);int[] textures=new int[2];boolean[] textured=new boolean[2];
        for(int n=0;n<2;n++){GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit+n);textures[n]=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);textured[n]=GL11.glIsEnabled(GL11.GL_TEXTURE_2D);}
        GlStateManager.setActiveTexture(active);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GlStateManager.pushMatrix();
        try{
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.enableDepth();GlStateManager.depthMask(true);GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.enableColorMaterial();GlStateManager.translate(0,0,50);GlStateManager.scale(scale,scale,-scale);
            FloatBuffer matrix=BufferUtils.createFloatBuffer(16);new Matrix4f().rotate(rotation).get(matrix);GlStateManager.multMatrix(matrix);
            RenderHelper.enableStandardItemLighting();manager.setPlayerViewY(180);manager.setRenderShadow(false);manager.renderEntity(npc,0,0,0,0,1,false);
        }finally{
            manager.setPlayerViewY(view);manager.setRenderShadow(shadow);
            // Restore through GlStateManager before popAttrib so its cache agrees with the restored GL state.
            if(lighting)GlStateManager.enableLighting();else GlStateManager.disableLighting();
            for(int n=0;n<lights.length;n++){if(lights[n])GlStateManager.enableLight(n);else GlStateManager.disableLight(n);}
            if(material)GlStateManager.enableColorMaterial();else GlStateManager.disableColorMaterial();GlStateManager.colorMaterial(face,mode);
            if(rescale)GlStateManager.enableRescaleNormal();else GlStateManager.disableRescaleNormal();
            if(depth)GlStateManager.enableDepth();else GlStateManager.disableDepth();GlStateManager.depthMask(depthWrite);GlStateManager.depthFunc(depthFunc);
            if(blend)GlStateManager.enableBlend();else GlStateManager.disableBlend();GlStateManager.tryBlendFuncSeparate(src,dst,srcAlpha,dstAlpha);
            if(alpha)GlStateManager.enableAlpha();else GlStateManager.disableAlpha();GlStateManager.alphaFunc(alphaFunc,alphaRef);
            if(cull)GlStateManager.enableCull();else GlStateManager.disableCull();GlStateManager.shadeModel(shade);
            GlStateManager.color(color.get(0),color.get(1),color.get(2),color.get(3));
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,lightX,lightY);
            for(int n=0;n<2;n++){GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit+n);GlStateManager.bindTexture(textures[n]);if(textured[n])GlStateManager.enableTexture2D();else GlStateManager.disableTexture2D();}
            GlStateManager.setActiveTexture(active);GL11.glPopAttrib();GlStateManager.popMatrix();
        }
    }
    private PuppetPreview(){}
}
