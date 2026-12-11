package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.layer.LayerHeadwear;
import noppes.npcs.client.layer.LayerInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.SkinLayersCompat;

/** CNPC's pixel headwear bypasses ModelPart.render and hides the vanilla hat. */
@Mixin(value=LayerHeadwear.class,remap=false,priority=1100)
public abstract class SkinLayersHeadwearMixin extends LayerInterface {
    protected SkinLayersHeadwearMixin(LivingEntityRenderer renderer) {super(renderer);}

    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IFFFFFF)V",at=@At("HEAD"),cancellable=true)
    private void cnpclines$headLayer(PoseStack stack,MultiBufferSource buffers,int light,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci) {
        if(CustomNpcs.HeadWearType!=1||npc.textureLocation==null||!(base instanceof PlayerModel<?> model))return;
        int tint=npc.hurtTime>0||npc.deathTime>0?0xffffff:npc.display.getTint();
        int color=(Math.round(alpha()*255)<<24)|(tint&0xffffff);
        if(SkinLayersCompat.render(npc,model,model.hat,stack,buffers.getBuffer(RenderType.entityTranslucent(npc.textureLocation)),
                light,LivingEntityRenderer.getOverlayCoords(npc,0),color,true))ci.cancel();
    }
}
