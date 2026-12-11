package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetMesh;

@Mixin(value=ModelRenderer.class,priority=900)
public abstract class PuppetModelPartMixin {
    @Inject(method="render(F)V",at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$render(float scale,CallbackInfo ci){if(PuppetMesh.render((ModelRenderer)(Object)this,scale))ci.cancel();}
    @Inject(method="postRender(F)V",at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$post(float scale,CallbackInfo ci){if(PuppetMesh.postRender((ModelRenderer)(Object)this,scale))ci.cancel();}
}
