package top.cnpclines.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetArmourers;

@Pseudo
@Mixin(targets={"moe.plushie.armourers_workshop.client.model.skin.ModelSkinLegs","moe.plushie.armourers_workshop.client.model.skin.ModelSkinOutfit"},remap=false)
public abstract class PuppetArmourersLegsMixin {
    @WrapMethod(method="renderLeftLeg(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;)V",remap=false)
    private void cnpclines$leftLeg(@Coerce Object part,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.LEFT_LEG,SkeletonDefinition.LEFT_LEGGINGS,2,12);
        try{original.call(part);}finally{if(active)PuppetArmourers.end();}
    }
    @WrapMethod(method="renderRightLeg(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;)V",remap=false)
    private void cnpclines$rightLeg(@Coerce Object part,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.RIGHT_LEG,SkeletonDefinition.RIGHT_LEGGINGS,-2,12);
        try{original.call(part);}finally{if(active)PuppetArmourers.end();}
    }
    @WrapMethod(method="renderSkirt(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;)V",remap=false)
    private void cnpclines$skirt(@Coerce Object part,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.TORSO,SkeletonDefinition.LEGGINGS_WAIST,0,0);
        try{original.call(part);}finally{if(active)PuppetArmourers.end();}
    }
}
