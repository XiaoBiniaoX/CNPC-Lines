package top.cnpclines.mixin.client;

import moe.plushie.armourers_workshop.core.client.bake.BakedArmature;
import moe.plushie.armourers_workshop.core.client.bake.BakedSkin;
import moe.plushie.armourers_workshop.core.client.other.ConcurrentRenderingContext;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintScheme;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.client.ArmourersPuppetMesh;
import top.cnpclines.puppet.client.PuppetClient;

@Mixin(targets="moe.plushie.armourers_workshop.core.client.skinrender.SkinRenderer",remap=false)
public abstract class ArmourersSkinRendererMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private static void cnpclines$bendSkin(BakedSkin skin,SkinPaintScheme scheme,BakedArmature armature,
                                         ConcurrentRenderingContext context,CallbackInfoReturnable<Integer> cir) {
        if(!(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc))return;
        var rig=PuppetClient.rig(npc);if(rig==null)return;
        int count=ArmourersPuppetMesh.render(skin,scheme,armature,context,rig);
        if(count>=0)cir.setReturnValue(count);
    }
}
