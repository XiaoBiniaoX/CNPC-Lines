package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelRenderer;
import noppes.npcs.client.model.ModelScaleRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetMesh;
import top.cnpclines.puppet.client.NpcSkinLayers;

@Mixin(value=ModelScaleRenderer.class,priority=900,remap=false)
public abstract class PuppetScalePartMixin {
    @Inject(method={"render(F)V","func_78785_a(F)V"},at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$render(float scale,CallbackInfo ci){ModelRenderer model=(ModelRenderer)(Object)this;if(NpcSkinLayers.render(model,scale,false)||PuppetMesh.render(model,scale))ci.cancel();}
    @Inject(method={"postRender(F)V","func_78794_c(F)V"},at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$post(float scale,CallbackInfo ci){if(PuppetMesh.postRender((ModelRenderer)(Object)this,scale))ci.cancel();}
}
