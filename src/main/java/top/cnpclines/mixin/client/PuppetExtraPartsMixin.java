package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import noppes.npcs.client.layer.LayerParts;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetClient;
import top.cnpclines.puppet.client.PuppetTransforms;

/** Keep head/body extras attached without replacing their own animation/material rendering. */
@Mixin(value=LayerParts.class,remap=false)
public abstract class PuppetExtraPartsMixin {
    @Redirect(method="renderPart",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/geom/ModelPart;translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",remap=true),require=2)
    private static void cnpclines$parent(ModelPart model,PoseStack stack) {
        var part=PuppetClient.part(model);
        if(part==null){model.translateAndRotate(stack);return;}
        PuppetTransforms.apply(stack,model,part.rig(),part.bone(),part.slim());
        if(part.bone()==SkeletonDefinition.TORSO)
            stack.mulPose(new Matrix4f().scaling(1/16f).mul(part.rig().skin(SkeletonDefinition.TORSO)).scale(16));
    }
}
