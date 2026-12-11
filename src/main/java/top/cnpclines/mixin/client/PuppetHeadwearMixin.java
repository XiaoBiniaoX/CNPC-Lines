package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import noppes.npcs.client.layer.LayerHeadwear;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetClient;

/** CNPC's 2D skin hat bypasses ModelPart.render; use the same head/hat matrices here. */
@Mixin(value=LayerHeadwear.class,remap=false)
public abstract class PuppetHeadwearMixin {
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;",remap=true))
    private com.mojang.blaze3d.vertex.VertexConsumer cnpclines$project(net.minecraft.client.renderer.MultiBufferSource buffers,net.minecraft.client.renderer.RenderType type) {
        var out=buffers.getBuffer(type);var viewport=PuppetClient.viewport;
        return viewport==null?out:viewport.projectBuffer(SkeletonDefinition.HAT,out);
    }
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void cnpclines$visibility(PoseStack stack,net.minecraft.client.renderer.MultiBufferSource buffers,int light,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci) {
        if(PuppetClient.viewport!=null&&PuppetClient.viewport.hidden(SkeletonDefinition.HAT)){ci.cancel();return;}
        if(top.cnpclines.client.NpcSkinLayers.renderHead((noppes.npcs.client.layer.LayerInterface)(Object)this,stack,buffers,light))ci.cancel();
    }

    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/geom/ModelPart;translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",remap=true))
    private void cnpclines$head(ModelPart head,PoseStack stack) {
        if(!(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc)||!top.cnpclines.puppet.PuppetPackets.supported(npc)) {head.translateAndRotate(stack);return;}
        var rig=PuppetClient.rig(npc);
        if(rig==null){head.translateAndRotate(stack);return;}
        PuppetClient.attach(new PuppetClient.Part(rig,SkeletonDefinition.HAT,npc.getType()==noppes.npcs.CustomEntities.entityNpcAlex,false,head),stack);
    }
}
