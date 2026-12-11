package top.cnpclines.mixin.client;

import moe.plushie.armourers_workshop.api.client.IGraphicsContext;
import moe.plushie.armourers_workshop.core.client.bake.BakedArmature;
import moe.plushie.armourers_workshop.core.client.render.state.EntityRenderState;
import moe.plushie.armourers_workshop.core.client.render.state.SkinRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import noppes.npcs.CustomEntities;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.puppet.PuppetPackets;
import top.cnpclines.puppet.client.PuppetClient;

/** Scope the optional AW mesh bridge to this NPC's wardrobe layer. */
@Pseudo
@Mixin(targets="moe.plushie.armourers_workshop.core.client.render.layer.SkinWardrobeLayer",remap=false)
public abstract class PuppetLayerMixin {
    // The vanilla RenderLayer call is already redirected by CNPCPlus. Scope AW's own call instead.
    @Redirect(method="abi$render(Lmoe/plushie/armourers_workshop/core/client/render/state/EntityRenderState;IIFFLmoe/plushie/armourers_workshop/api/client/IGraphicsContext;)V",
        at=@At(value="INVOKE",target="Lmoe/plushie/armourers_workshop/core/client/render/state/SkinRenderState;render(Lmoe/plushie/armourers_workshop/core/client/render/state/EntityRenderState;Lmoe/plushie/armourers_workshop/core/client/bake/BakedArmature;IILmoe/plushie/armourers_workshop/api/client/IGraphicsContext;)I"),
        remap=false,require=0)
    private int cnpclines$layer(SkinRenderState skins,EntityRenderState state,BakedArmature armature,
            int light,int overlay,IGraphicsContext context) {
        if(!(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc)||state.id()!=npc.getId()||!PuppetPackets.supported(npc)
                ||!(((RenderLayer<?,?>)(Object)this).getParentModel() instanceof HumanoidModel<?> model)) {
            return skins.render(state,armature,light,overlay,context);
        }
        var rig=PuppetClient.rig(npc);
        if(rig==null)return skins.render(state,armature,light,overlay,context);
        var before=PuppetClient.workshop;
        try {
            PuppetClient.workshop=new PuppetClient.Workshop(rig,model,npc.getType()==CustomEntities.entityNpcAlex);
            return skins.render(state,armature,light,overlay,context);
        } finally {
            PuppetClient.workshop=before;
        }
    }
}
