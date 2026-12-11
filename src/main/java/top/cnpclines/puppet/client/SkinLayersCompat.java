package top.cnpclines.puppet.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tr7zw.skinlayers.SkinLayersModBase;
import dev.tr7zw.skinlayers.api.Mesh;
import dev.tr7zw.skinlayers.api.OffsetProvider;
import dev.tr7zw.skinlayers.api.SkinLayersAPI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import noppes.npcs.CustomEntities;
import noppes.npcs.entity.EntityCustomNpc;
import org.lwjgl.opengl.GL11;
import top.cnpclines.puppet.SkeletonDefinition;

/** Loaded exclusively by the optional client mixins. Mesh generation stays in Skin Layers. */
public final class SkinLayersCompat {
    private record Key(ResourceLocation location,AbstractTexture texture,int id,boolean slim,
                       float voxel,float body,float head,boolean fast,boolean iris) {}
    private record Skin(Mesh[] meshes,Map<Integer,List<PuppetMesh.Quad>> bent) {}
    private static final Cache<Key,Skin> SKINS=CacheBuilder.newBuilder().maximumSize(128)
        .expireAfterAccess(10,TimeUnit.MINUTES).build();

    public static void invalidate(ResourceLocation location) {
        SKINS.asMap().keySet().removeIf(key->key.location.equals(location));
    }
    public static void invalidate(AbstractTexture texture) {
        SKINS.asMap().keySet().removeIf(key->key.texture==texture);
    }

    /** True means this NPC overlay was replaced (including its hidden/empty state). */
    public static boolean render(EntityCustomNpc npc,PlayerModel<?> model,ModelPart layer,PoseStack stack,
                                 VertexConsumer out,int light,int overlay,int color,boolean pixelHeadwear) {
        if(!PuppetClient.supported(npc))return false;
        var config=SkinLayersModBase.config;
        boolean slim=npc.getType()==CustomEntities.entityNpcAlex;
        ModelPart parent;SkeletonDefinition bone;OffsetProvider offset;int index;boolean enabled;
        if(layer==model.hat) {
            parent=model.head;bone=SkeletonDefinition.HAT;index=0;offset=OffsetProvider.HEAD;
            enabled=config.enableHat&&!SkinLayersModBase.hideHeadLayers.contains(npc.getItemBySlot(EquipmentSlot.HEAD).getItem());
        } else if(layer==model.jacket) {
            parent=model.body;bone=SkeletonDefinition.TORSO;index=1;offset=OffsetProvider.BODY;enabled=config.enableJacket;
        } else if(layer==model.leftSleeve) {
            parent=model.leftArm;bone=SkeletonDefinition.LEFT_ARM;index=2;
            offset=slim?OffsetProvider.LEFT_ARM_SLIM:OffsetProvider.LEFT_ARM;enabled=config.enableLeftSleeve;
        } else if(layer==model.rightSleeve) {
            parent=model.rightArm;bone=SkeletonDefinition.RIGHT_ARM;index=3;
            offset=slim?OffsetProvider.RIGHT_ARM_SLIM:OffsetProvider.RIGHT_ARM;enabled=config.enableRightSleeve;
        } else if(layer==model.leftPants) {
            parent=model.leftLeg;bone=SkeletonDefinition.LEFT_LEG;index=4;offset=OffsetProvider.LEFT_LEG;enabled=config.enableLeftPants;
        } else if(layer==model.rightPants) {
            parent=model.rightLeg;bone=SkeletonDefinition.RIGHT_LEG;index=5;offset=OffsetProvider.RIGHT_LEG;enabled=config.enableRightPants;
        } else return false;
        if(!npc.display.isShowingLayers())return true;
        if(!enabled||npc.textureLocation==null)return false;
        var mc=Minecraft.getInstance();
        if(npc!=PuppetClient.preview&&npc.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())>
                (double)config.renderDistanceLOD*config.renderDistanceLOD)return false;
        var texture=mc.getTextureManager().getTexture(npc.textureLocation,null);
        if(texture==null)return false;
        var key=new Key(npc.textureLocation,texture,texture.getId(),slim,config.baseVoxelSize,
            config.bodyVoxelWidthSize,config.headVoxelSize,config.fastRender,config.irisCompatibilityMode);
        Skin skin=SKINS.getIfPresent(key);
        if(skin==null) {
            // Read the resolved GPU texture once: CNPC URLs, player skins and generated skins share this path.
            // No image is retained, and downloaded/reloaded textures invalidate their previous mesh.
            int previous=GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
            GlStateManager._bindTexture(key.id);
            try {
                int width=GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH);
                int height=GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT);
                if(width!=64||(height!=64&&height!=32))return false;
                try(var image=new NativeImage(width,height,false)) {
                    image.downloadTexture(0,false);
                    var helper=SkinLayersAPI.getMeshHelper();
                    Mesh[] meshes={helper.create3DMesh(image,8,8,8,32,0,false,.6f),Mesh.EMPTY,Mesh.EMPTY,Mesh.EMPTY,Mesh.EMPTY,Mesh.EMPTY};
                    if(height==64) {
                        meshes[1]=helper.create3DMesh(image,8,12,4,16,32,true,0);
                        meshes[2]=helper.create3DMesh(image,slim?3:4,12,4,48,48,true,-2);
                        meshes[3]=helper.create3DMesh(image,slim?3:4,12,4,40,32,true,-2);
                        meshes[4]=helper.create3DMesh(image,4,12,4,0,48,true,0);
                        meshes[5]=helper.create3DMesh(image,4,12,4,0,32,true,0);
                    }
                    skin=new Skin(meshes,new HashMap<>());
                    SKINS.put(key,skin);
                }
            } finally {GlStateManager._bindTexture(previous);}
        }
        if(!parent.visible||(!pixelHeadwear&&!layer.visible)||layer.skipDraw)return true;
        var rig=PuppetClient.rig(npc);var viewport=PuppetClient.viewport;
        if(viewport!=null&&rig==PuppetClient.previewSkeleton) {
            if(viewport.hidden(bone)||(bone==SkeletonDefinition.HAT&&viewport.hidden(SkeletonDefinition.HEAD)))return true;
            out=viewport.projectBuffer(bone,out);
        }
        Mesh mesh=skin.meshes[index];
        stack.pushPose();
        try {
            if(rig==null) {
                parent.translateAndRotate(stack);
                mesh.reset();offset.applyOffset(stack,mesh);
                mesh.render(null,stack,out,light,overlay,color);
            } else {
                PuppetTransforms.apply(stack,parent,rig,bone,slim);
                List<PuppetMesh.Quad> quads=skin.bent.get(index);
                if(quads==null) {
                    var local=new PoseStack();mesh.reset();offset.applyOffset(local,mesh);
                    quads=PuppetMesh.capture(buffer->mesh.render(null,local,buffer,0,0,-1),bone.bendable);
                    skin.bent.put(index,quads);
                }
                PuppetMesh.render(quads,new PuppetClient.Part(rig,bone,slim,true,parent,null),stack.last(),out,light,overlay,color);
            }
        } finally {stack.popPose();}
        return true;
    }
    private SkinLayersCompat() {}
}
