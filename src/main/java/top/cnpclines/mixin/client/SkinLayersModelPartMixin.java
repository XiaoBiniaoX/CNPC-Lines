package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.SkinLayersCompat;

/** Run before the puppet replaces vanilla cubes, and only replace actual NPC overlays. */
@Mixin(value=ModelPart.class,priority=1100)
public abstract class SkinLayersModelPartMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",at=@At("HEAD"),cancellable=true)
    private void cnpclines$skinLayer(PoseStack stack,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci) {
        if(!(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc))return;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(npc);
        if(renderer instanceof RenderNPCInterface<?,?> living&&living.getModel() instanceof PlayerModel<?> model&&
            SkinLayersCompat.render(npc,model,(ModelPart)(Object)this,stack,out,light,overlay,color,false))ci.cancel();
    }
}
