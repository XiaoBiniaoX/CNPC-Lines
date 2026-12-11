package top.cnpclines.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetArmourers;

@Pseudo
@Mixin(targets={"moe.plushie.armourers_workshop.client.model.skin.ModelSkinHead","moe.plushie.armourers_workshop.client.model.skin.ModelSkinOutfit"},remap=false)
public abstract class PuppetArmourersHeadMixin {
    @WrapMethod(method="renderHead(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;)V",remap=false)
    private void cnpclines$head(@Coerce Object part,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.HEAD,SkeletonDefinition.HELMET,0,0);
        try{original.call(part);}finally{if(active)PuppetArmourers.end();}
    }
}
