package top.cnpclines.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import top.cnpclines.puppet.client.PuppetClient;

@Mixin(RenderManager.class)
public abstract class PuppetRenderContextMixin {
    // Chain with CNPCPlus's shader redirect. Explicit MCP/SRG selectors also cover the legacy AP.
    @WrapOperation(method={"renderEntity(Lnet/minecraft/entity/Entity;DDDFFZ)V","func_188391_a(Lnet/minecraft/entity/Entity;DDDFFZ)V"},at={
        @At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/Render;doRender(Lnet/minecraft/entity/Entity;DDDFF)V"),
        @At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/Render;func_76986_a(Lnet/minecraft/entity/Entity;DDDFF)V")
    },remap=false,require=1,allow=1)
    private void cnpclines$render(Render<Entity> renderer,Entity entity,double x,double y,double z,float yaw,float partial,Operation<Void> original){
        boolean scoped=PuppetClient.beginRender(renderer,entity);
        try{original.call(renderer,entity,x,y,z,yaw,partial);}finally{if(scoped)PuppetClient.end();}
    }
}
