package top.cnpclines.mixin.client;

import moe.plushie.armourers_workshop.core.client.bake.BakedArmature;
import moe.plushie.armourers_workshop.core.client.bake.BakedSkin;
import moe.plushie.armourers_workshop.core.client.other.ConcurrentRenderingContext;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintScheme;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.client.PuppetClient;
import top.cnpclines.puppet.client.PuppetWorkshop;

/** Absent AW targets are skipped; no common/client entry point links its classes. */
@Pseudo
@Mixin(targets="moe.plushie.armourers_workshop.core.client.skinrender.SkinRenderer",remap=false)
public abstract class PuppetWorkshopMixin {
    @Inject(method="render(Lmoe/plushie/armourers_workshop/core/client/bake/BakedSkin;Lmoe/plushie/armourers_workshop/core/skin/texture/SkinPaintScheme;Lmoe/plushie/armourers_workshop/core/client/bake/BakedArmature;Lmoe/plushie/armourers_workshop/core/client/other/ConcurrentRenderingContext;)I",
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private static void cnpclines$render(BakedSkin skin,SkinPaintScheme scheme,BakedArmature armature,
            ConcurrentRenderingContext context,CallbackInfoReturnable<Integer> ci) {
        var frame=PuppetClient.workshop;
        if(frame!=null)ci.setReturnValue(PuppetWorkshop.render(skin,scheme,armature,context,frame));
    }
}
