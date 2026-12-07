package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import noppes.npcs.client.layer.LayerParts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.puppet.client.PuppetClient;

/** Native head/body extras retain their own animation beneath the puppet attachment transform. */
@Mixin(value=LayerParts.class,remap=false)
public abstract class PuppetPartsMixin {
    @Redirect(method="renderPart",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/geom/ModelPart;translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",remap=true))
    private static void cnpclines$parent(ModelPart model,PoseStack stack) {
        var part=PuppetClient.part(model);
        if(part==null){model.translateAndRotate(stack);return;}
        PuppetClient.attach(part,stack);
    }
}
