package top.cnpclines.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tr7zw.skinlayers.SkinLayersModBase;
import dev.tr7zw.skinlayers.accessor.HttpTextureAccessor;
import dev.tr7zw.skinlayers.accessor.NativeImageAccessor;
import dev.tr7zw.skinlayers.api.Mesh;
import dev.tr7zw.skinlayers.api.OffsetProvider;
import dev.tr7zw.skinlayers.api.SkinLayersAPI;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.CustomEntities;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.ClientProxy;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.shared.client.util.ImageDownloadAlt;
import top.cnpclines.puppet.PuppetPackets;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetClient;
import top.cnpclines.puppet.client.PuppetMesh;

/** Skin Layers 3D 1.12 API bridge. Loaded only when the optional mod is present. */
final class SkinLayersBridge {
    private record Key(ResourceLocation skin,boolean slim,boolean fast,float baseSize,float bodySize,float headSize) {}
    private record Layers(AbstractTexture texture,NativeImage image,Layer[] parts) {}
    private static final Cache<Key,Layers> CACHE=CacheBuilder.newBuilder().expireAfterAccess(60,TimeUnit.SECONDS).build();
    private static final Layer[] EMPTY=new Layer[0];

    private static final class Layer {
        final Mesh mesh;
        final OffsetProvider offset;
        List<PuppetMesh.Quad> quads;
        Layer(Mesh mesh,OffsetProvider offset){this.mesh=mesh;this.offset=offset;}
    }

    static void clear(){CACHE.invalidateAll();}

    private static PlayerModel<?> model(EntityCustomNpc npc) {
        if(npc.modelData.hasEntity()||ClientProxy.data!=npc.modelData)return null;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(npc);
        return renderer instanceof RenderCustomNpc<?,?> custom&&custom.npcmodel==ClientProxy.playerModel
                ?ClientProxy.playerModel:null;
    }

    static boolean render(EntityCustomNpc npc,ModelPart outer,PoseStack stack,VertexConsumer out,
            int light,int overlay,float r,float g,float b,float a) {
        var model=model(npc);if(model==null)return false;
        var config=SkinLayersModBase.config;
        int index;ModelPart base;SkeletonDefinition bone;boolean enabled;
        if(outer==model.hat){index=0;base=model.head;bone=SkeletonDefinition.HAT;enabled=config.enableHat;}
        else if(outer==model.jacket){index=1;base=model.body;bone=SkeletonDefinition.TORSO;enabled=config.enableJacket;}
        else if(outer==model.leftSleeve){index=2;base=model.leftArm;bone=SkeletonDefinition.LEFT_ARM;enabled=config.enableLeftSleeve;}
        else if(outer==model.rightSleeve){index=3;base=model.rightArm;bone=SkeletonDefinition.RIGHT_ARM;enabled=config.enableRightSleeve;}
        else if(outer==model.leftPants){index=4;base=model.leftLeg;bone=SkeletonDefinition.LEFT_LEG;enabled=config.enableLeftPants;}
        else if(outer==model.rightPants){index=5;base=model.rightLeg;bone=SkeletonDefinition.RIGHT_LEG;enabled=config.enableRightPants;}
        else return false;
        if(!enabled||!near(npc))return false;
        Layer[] layers=layers(npc);if(layers.length==0)return false;
        if(outer.visible&&!outer.skipDraw&&base.visible)draw(npc,base,bone,layers[index],stack,out,light,overlay,r,g,b,a);
        return true;
    }

    static boolean renderHead(EntityCustomNpc npc,HumanoidModel<?> base,PoseStack stack,MultiBufferSource buffers,int light) {
        if(CustomNpcs.HeadWearType!=1||base!=model(npc)||!SkinLayersModBase.config.enableHat||!near(npc))return false;
        Layer[] layers=layers(npc);if(layers.length==0)return false;
        int tint=npc.hurtTime>0||npc.deathTime>0?0xFFFFFF:npc.display.getTint();
        float alpha=npc.isInvisible()?0.15f:0.99f;
        if(base.head.visible)draw(npc,base.head,SkeletonDefinition.HAT,layers[0],stack,
                buffers.getBuffer(RenderType.entityTranslucent(npc.textureLocation)),light,LivingEntityRenderer.getOverlayCoords(npc,0),
                (tint>>16&255)/255f,(tint>>8&255)/255f,(tint&255)/255f,alpha);
        return true;
    }

    private static boolean near(EntityCustomNpc npc) {
        var config=SkinLayersModBase.config;
        // Compatibility mode selects ModelPart rendering in Skin Layers; it is not an off switch.
        return PuppetClient.viewport!=null||npc.distanceToSqr(
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())<=(double)config.renderDistanceLOD*config.renderDistanceLOD;
    }

    private static Layer[] layers(EntityCustomNpc npc) {
        if(npc.textureLocation==null)return EMPTY;
        var mc=Minecraft.getInstance();var config=SkinLayersModBase.config;
        boolean slim=npc.getType()==CustomEntities.entityNpcAlex;
        Key key=new Key(npc.textureLocation,slim,config.fastRender,config.baseVoxelSize,config.bodyVoxelWidthSize,config.headVoxelSize);
        AbstractTexture texture=mc.getTextureManager().getTexture(key.skin());
        NativeImage image=texture instanceof DynamicTexture dynamic?dynamic.getPixels():null;
        if(texture instanceof DynamicTexture&&(image==null||!((NativeImageAccessor)(Object)image).skinlayers$isAllocated()))return EMPTY;
        Layers cached=CACHE.getIfPresent(key);
        if(cached!=null&&cached.texture()==texture&&cached.image()==image)return cached.parts();
        Layer[] parts=EMPTY;
        if(image!=null)parts=build(image,slim);
        else if(texture instanceof HttpTextureAccessor http) {
            // The accessor reads a fresh image from disk; this bridge owns and closes it.
            try(NativeImage skin=http.getImage()) {
                if(skin==null)return EMPTY;
                parts=build(skin,slim);
            } catch(java.io.FileNotFoundException ex) {
                return EMPTY; // Skin download has not finished; retain 2D and retry next frame.
            }
        } else if(texture instanceof ImageDownloadAlt download) {
            // CNPC's URL skins use their own downloader rather than vanilla HttpTexture.
            if(download.cacheFile==null||!download.cacheFile.isFile())return EMPTY;
            try(var stream=new java.io.FileInputStream(download.cacheFile);NativeImage skin=NativeImage.read(stream)) {
                parts=build(skin,slim);
            } catch(IOException ex) {
                return EMPTY;
            }
        }
        else {
            var resource=mc.getResourceManager().getResource(key.skin());
            if(resource.isPresent()) {
                try(var stream=resource.get().open();NativeImage skin=NativeImage.read(stream)) {
                    parts=build(skin,slim);
                } catch(IOException ex) {
                    org.slf4j.LoggerFactory.getLogger(SkinLayersBridge.class).warn("Unable to read NPC skin {}",key.skin(),ex);
                }
            }
        }
        CACHE.put(key,new Layers(texture,image,parts));
        return parts;
    }

    private static Layer[] build(NativeImage image,boolean slim) {
        if(image.getWidth()!=64||image.getHeight()!=64)return EMPTY;
        var helper=SkinLayersAPI.getMeshHelper();int armWidth=slim?3:4;
        return new Layer[]{
                new Layer(helper.create3DMesh(image,8,8,8,32,0,false,0.6f),OffsetProvider.HEAD),
                new Layer(helper.create3DMesh(image,8,12,4,16,32,true,0),OffsetProvider.BODY),
                new Layer(helper.create3DMesh(image,armWidth,12,4,48,48,true,-2),slim?OffsetProvider.LEFT_ARM_SLIM:OffsetProvider.LEFT_ARM),
                new Layer(helper.create3DMesh(image,armWidth,12,4,40,32,true,-2),slim?OffsetProvider.RIGHT_ARM_SLIM:OffsetProvider.RIGHT_ARM),
                new Layer(helper.create3DMesh(image,4,12,4,0,48,true,0),OffsetProvider.LEFT_LEG),
                new Layer(helper.create3DMesh(image,4,12,4,0,32,true,0),OffsetProvider.RIGHT_LEG)};
    }

    private static void draw(EntityCustomNpc npc,ModelPart base,SkeletonDefinition bone,Layer layer,PoseStack stack,VertexConsumer out,
            int light,int overlay,float r,float g,float b,float a) {
        var rig=PuppetPackets.supported(npc)?PuppetClient.rig(npc):null;
        if(PuppetClient.viewport!=null&&(PuppetClient.viewport.hidden(bone)
                ||bone==SkeletonDefinition.HAT&&PuppetClient.viewport.hidden(SkeletonDefinition.HEAD)))return;
        stack.pushPose();
        try {
            if(rig==null) {
                base.translateAndRotate(stack);
                layer.mesh.reset();layer.offset.applyOffset(stack,layer.mesh);
                layer.mesh.render(null,stack,out,light,overlay,r,g,b,a);
            } else {
                var part=new PuppetClient.Part(rig,bone,npc.getType()==CustomEntities.entityNpcAlex,bone!=SkeletonDefinition.HAT,base);
                PuppetClient.transform(part,stack);
                if(layer.quads==null)layer.quads=PuppetMesh.capture(buffer->{
                    PoseStack local=new PoseStack();layer.mesh.reset();layer.offset.applyOffset(local,layer.mesh);
                    layer.mesh.render(null,local,buffer,0,0,0xFFFFFFFF);
                },bone.bendable);
                PuppetMesh.render(part,layer.quads,stack.last(),out,light,overlay,r,g,b,a);
            }
        } finally {
            stack.popPose();
        }
    }

    private SkinLayersBridge() {}
}
