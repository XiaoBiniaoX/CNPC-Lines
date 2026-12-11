package top.cnpclines.mixin.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import noppes.npcs.client.layer.LayerInterface;
import noppes.npcs.client.layer.LayerNpcCloak;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import top.cnpclines.puppet.client.PuppetMesh;

@Mixin(value=LayerNpcCloak.class,remap=false)
public abstract class PuppetCloakLayerMixin extends LayerInterface {
    public PuppetCloakLayerMixin(RenderLiving render){super(render);}
    @Group(name="puppetCloakParent",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V",ordinal=1),require=0)
    private void cnpclines$body(float x,float y,float z){if(!PuppetMesh.postRender(model.bipedBody,1/16f))GlStateManager.translate(x,y,z);}
    @Group(name="puppetCloakParent",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GlStateManager;func_179109_b(FFF)V",ordinal=1),require=0)
    private void cnpclines$bodySrg(float x,float y,float z){cnpclines$body(x,y,z);}
}
