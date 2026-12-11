package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.PuppetPackets;
import top.cnpclines.puppet.client.PuppetClient;

/** The Workshop copies vanilla angles; the puppet matrices replace those angles while enabled. */
@Pseudo
@Mixin(targets="moe.plushie.armourers_workshop.client.model.skin.ModelTypeHelper",remap=false)
public abstract class PuppetArmourersPoseMixin {
    @Inject(method="setRotationFromModelBiped(Lnet/minecraft/client/model/ModelBiped;)V",at=@At("RETURN"),require=1,remap=false)
    private void cnpclines$neutralAngles(ModelBiped source,CallbackInfo ci){
        if(PuppetClient.currentNpc==null||!PuppetPackets.supported(PuppetClient.currentNpc)||PuppetClient.rig(PuppetClient.currentNpc)==null)return;
        ModelBiped model=(ModelBiped)(Object)this;
        for(ModelRenderer part:new ModelRenderer[]{model.bipedHead,model.bipedHeadwear,model.bipedBody,model.bipedRightArm,model.bipedLeftArm,model.bipedRightLeg,model.bipedLeftLeg}){
            part.rotateAngleX=part.rotateAngleY=part.rotateAngleZ=0;
        }
    }
}
