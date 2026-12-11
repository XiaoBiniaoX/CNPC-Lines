package top.cnpclines.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import noppes.npcs.client.layer.LayerInterface;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.CNPCLines;

/** Keep optional Skin Layers classes behind a client-only presence check. */
@Mod.EventBusSubscriber(modid=CNPCLines.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class NpcSkinLayers {
    private static final boolean LOADED=ModList.get().isLoaded("skinlayers3d");

    public static boolean render(ModelPart model,PoseStack stack,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
        return LOADED&&RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc
                &&SkinLayersBridge.render(npc,model,stack,out,light,overlay,r,g,b,a);
    }

    public static boolean renderHead(LayerInterface layer,PoseStack stack,MultiBufferSource buffers,int light) {
        return LOADED&&RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc
                &&SkinLayersBridge.renderHead(npc,layer.base,stack,buffers,light);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        if(LOADED)event.registerReloadListener((ResourceManagerReloadListener)manager->SkinLayersBridge.clear());
    }

    private NpcSkinLayers() {}
}
