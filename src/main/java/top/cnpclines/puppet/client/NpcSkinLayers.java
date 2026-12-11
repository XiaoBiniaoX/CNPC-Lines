package top.cnpclines.puppet.client;

import java.lang.reflect.Field;
import java.util.*;
import dev.tr7zw.skinlayers.Config;
import dev.tr7zw.skinlayers.SkinLayersModBase;
import dev.tr7zw.skinlayers.opengl.NativeImage;
import dev.tr7zw.skinlayers.render.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import noppes.npcs.entity.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector3f;
import top.cnpclines.puppet.*;

/** Optional 1.12.2 Skin Layers bridge. Only Bridge resolves the optional API. */
public final class NpcSkinLayers {
    private static final boolean AVAILABLE=Loader.isModLoaded("skinlayers3d");
    public static void init(){if(AVAILABLE)((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager()).registerReloadListener(manager->Bridge.CACHE.clear());}
    public static boolean render(ModelRenderer model,float scale,boolean nativeHead){return AVAILABLE&&Bridge.render(model,scale,nativeHead);}

    private static final class Bridge {
        private static final Map<ITextureObject,Skin> CACHE=new WeakHashMap<>();
        private static final Field CUBES=field(CustomizableModelPart.class,"cubes"),POLYGONS=field(CustomizableCube.class,"polygons");
        private static final Class<?> POLYGON=POLYGONS.getType().getComponentType();
        private static final Field VERTICES=field(POLYGON,"vertices");
        private static final Class<?> VERTEX=VERTICES.getType().getComponentType();
        private static final Field POS=field(VERTEX,"pos"),U=field(VERTEX,"u"),V=field(VERTEX,"v");

        private static Field field(Class<?> type,String name){
            try{Field field=type.getDeclaredField(name);field.setAccessible(true);return field;}
            catch(ReflectiveOperationException ex){throw new IllegalStateException("Unsupported 3D Skin Layers mesh API",ex);}
        }
        private static final class Skin {
            final int texture;final NativeImage image;final Map<Integer,List<PuppetMesh.Quad>> meshes=new HashMap<>();
            float voxel,body,head;
            Skin(int texture,NativeImage image){this.texture=texture;this.image=image;}
            List<PuppetMesh.Quad> mesh(int layer,boolean slim,Config config){
                if(voxel!=config.baseVoxelSize||body!=config.bodyVoxelWidthSize||head!=config.headVoxelSize){meshes.clear();voxel=config.baseVoxelSize;body=config.bodyVoxelWidthSize;head=config.headVoxelSize;}
                int key=layer+(slim?6:0);return meshes.computeIfAbsent(key,ignored->build(image,layer,slim,config));
            }
        }
        static boolean render(ModelRenderer model,float scale,boolean nativeHead){
            EntityCustomNpc npc=PuppetClient.currentNpc;ModelBiped biped=PuppetClient.currentModel;
            if(npc==null||PuppetClient.armorModel!=null||!(biped instanceof ModelPlayer)||!PuppetPackets.supported(npc))return false;
            ModelPlayer player=(ModelPlayer)biped;int layer;
            if(model==player.bipedHeadwear)layer=0;
            else if(model==player.bipedBodyWear)layer=1;
            else if(model==player.bipedLeftArmwear)layer=2;
            else if(model==player.bipedRightArmwear)layer=3;
            else if(model==player.bipedLeftLegwear)layer=4;
            else if(model==player.bipedRightLegwear)layer=5;
            else return false;
            Config config=SkinLayersModBase.config;
            if(config==null||!(layer==0?config.enableHat:layer==1?config.enableJacket:layer==2?config.enableLeftSleeve:layer==3?config.enableRightSleeve:layer==4?config.enableLeftPants:config.enableRightPants))return false;
            if(!model.showModel||!nativeHead&&model.isHidden)return true;
            Minecraft mc=Minecraft.getMinecraft();
            if(npc!=PuppetClient.preview&&mc.player!=null&&mc.player.getDistanceSq(npc)>(double)config.renderDistanceLOD*config.renderDistanceLOD)return false;
            if(npc.textureLocation==null)return false;
            ITextureObject texture=mc.getTextureManager().getTexture(npc.textureLocation);
            if(texture==null)return false;
            Skin skin=CACHE.get(texture);
            if(skin==null&&texture instanceof ThreadDownloadImageData&&ReflectionHelper.getPrivateValue(ThreadDownloadImageData.class,(ThreadDownloadImageData)texture,"bufferedImage","field_110560_d")==null)return false;
            int bound=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            try{
                int id=texture.getGlTextureId();
                if(skin==null||skin.texture!=id){
                    GlStateManager.bindTexture(id);
                    int width=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH),height=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT);
                    // Other texture layouts keep CNPC's own renderer.
                    if(width!=64||height!=64&&height!=32)return false;
                    NativeImage image=new NativeImage(width,height,false);
                    GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT);
                    try{image.downloadTexture(0,false);}finally{GL11.glPopClientAttrib();}
                    skin=new Skin(id,image);CACHE.put(texture,skin);
                }
            }finally{GlStateManager.bindTexture(bound);}
            if(layer!=0&&skin.image.getHeight()!=64)return false;
            List<PuppetMesh.Quad> mesh=skin.mesh(layer,npc instanceof EntityNpcAlex,config);
            PuppetClient.Part part=PuppetClient.part(model);PuppetWorkbench viewport=PuppetClient.viewport;
            if(part!=null&&viewport!=null&&(viewport.hidden(part.bone())||viewport.hidden(part.node())))return true;
            if(nativeHead){
                if(npc.hurtTime<=0&&npc.deathTime<=0){int tint=npc.display.getTint();GlStateManager.color((tint>>16&255)/255f,(tint>>8&255)/255f,(tint&255)/255f,npc.isInvisible()?.15f:1);}
                mc.getTextureManager().bindTexture(npc.textureLocation);
            }
            GlStateManager.pushMatrix();boolean normalized=GL11.glIsEnabled(GL11.GL_NORMALIZE);
            try{
                if(part==null)(nativeHead?biped.bipedHead:model).postRender(scale);else PuppetMesh.transform(part,part.bone(),scale);
                if(part!=null&&nativeHead&&viewport!=null)viewport.projectAttachmentControls(SkeletonDefinition.HAT,PuppetMesh.currentMatrix());
                GL11.glEnable(GL11.GL_NORMALIZE);PuppetMesh.draw(part,scale,mesh);
            }finally{if(!normalized)GL11.glDisable(GL11.GL_NORMALIZE);GlStateManager.popMatrix();}
            return true;
        }
        /** Match 1.2.0's voxel sizes and asymmetric arm pivots before joint skinning. */
        static List<PuppetMesh.Quad> build(NativeImage image,int layer,boolean slim,Config config){
            boolean head=layer==0,body=layer==1,arm=layer==2||layer==3;
            int width=head||body?8:arm&&slim?3:4,height=head?8:12,depth=head?8:4;
            int u=layer==0?32:layer==1?16:layer==2?48:layer==3?40:0,v=layer==0?0:layer==2||layer==4?48:32;
            float sx=head?config.headVoxelSize:body?config.bodyVoxelWidthSize:config.baseVoxelSize,sy=head?config.headVoxelSize:1.035f,sz=head?config.headVoxelSize:config.baseVoxelSize;
            float dx=arm?(slim?7.984f:15.968f)/16*(layer==3?-1:1):0,dy=head?0:body?.6f/16:arm?.4f/16:-.2f/16;
            CustomizableModelPart generated=SolidPixelWrapper.wrapBox(image,width,height,depth,u,v,!head,head?.6f:body?-.8f:arm?-2.5f:0);
            List<PuppetMesh.Quad> mesh=new ArrayList<>();
            try{
                for(Object cube:(List<?>)CUBES.get(generated))for(Object polygon:(Object[])POLYGONS.get(cube)){
                    if(polygon==null)continue;
                    Object[] vertices=(Object[])VERTICES.get(polygon);PuppetMesh.Vertex[] quad=new PuppetMesh.Vertex[4];
                    for(int i=0;i<4;i++){Vector3f p=(Vector3f)POS.get(vertices[i]);quad[i]=new PuppetMesh.Vertex((p.x+dx)*sx,(p.y+dy)*sy,p.z*sz,U.getFloat(vertices[i]),V.getFloat(vertices[i]));}
                    mesh.add(new PuppetMesh.Quad(quad[0],quad[1],quad[2],quad[3]));
                }
            }catch(IllegalAccessException ex){throw new IllegalStateException("Cannot read 3D Skin Layers mesh",ex);}
            return mesh;
        }
    }
    private NpcSkinLayers(){}
}
