package top.cnpclines.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetArmourers;

@Pseudo
@Mixin(targets={"moe.plushie.armourers_workshop.client.model.skin.ModelSkinChest","moe.plushie.armourers_workshop.client.model.skin.ModelSkinOutfit"},remap=false)
public abstract class PuppetArmourersBodyMixin {
    @WrapMethod(method="renderChest(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;)V",remap=false)
    private void cnpclines$chest(@Coerce Object part,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.TORSO,SkeletonDefinition.CHESTPLATE,0,0);
        try{original.call(part);}finally{if(active)PuppetArmourers.end();}
    }
    @WrapMethod(method="renderLeftArm(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;Z)V",remap=false)
    private void cnpclines$leftArm(@Coerce Object part,boolean slimOffset,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.LEFT_ARM,SkeletonDefinition.CHESTPLATE,5,2);
        try{original.call(part,slimOffset);}finally{if(active)PuppetArmourers.end();}
    }
    @WrapMethod(method="renderRightArm(Lmoe/plushie/armourers_workshop/client/render/SkinPartRenderData;Z)V",remap=false)
    private void cnpclines$rightArm(@Coerce Object part,boolean slimOffset,Operation<Void> original){
        boolean active=PuppetArmourers.begin(SkeletonDefinition.RIGHT_ARM,SkeletonDefinition.CHESTPLATE,-5,2);
        try{original.call(part,slimOffset);}finally{if(active)PuppetArmourers.end();}
    }
}
