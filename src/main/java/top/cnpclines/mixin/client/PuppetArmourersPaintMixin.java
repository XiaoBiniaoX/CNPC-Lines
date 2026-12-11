package top.cnpclines.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.PuppetArmourers;

/** Workshop skin paint is drawn separately from its voxel parts. */
@Pseudo
@Mixin(targets={"moe.plushie.armourers_workshop.client.model.skin.ModelSkinHead","moe.plushie.armourers_workshop.client.model.skin.ModelSkinChest","moe.plushie.armourers_workshop.client.model.skin.ModelSkinLegs","moe.plushie.armourers_workshop.client.model.skin.ModelSkinFeet","moe.plushie.armourers_workshop.client.model.skin.ModelSkinOutfit"},remap=false)
public abstract class PuppetArmourersPaintMixin {
    @WrapOperation(method="render(Lnet/minecraft/entity/Entity;Lmoe/plushie/armourers_workshop/common/skin/data/Skin;Lmoe/plushie/armourers_workshop/client/render/SkinRenderData;)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ModelRenderer;func_78785_a(F)V",remap=false),require=1,remap=false)
    private void cnpclines$paint(ModelRenderer part,float scale,Operation<Void> original){
        ModelBiped model=(ModelBiped)(Object)this;SkeletonDefinition bone;
        if(part==model.bipedHead)bone=SkeletonDefinition.HEAD;
        else if(part==model.bipedBody)bone=SkeletonDefinition.TORSO;
        else if(part==model.bipedLeftArm)bone=SkeletonDefinition.LEFT_ARM;
        else if(part==model.bipedRightArm)bone=SkeletonDefinition.RIGHT_ARM;
        else if(part==model.bipedLeftLeg)bone=SkeletonDefinition.LEFT_LEG;
        else if(part==model.bipedRightLeg)bone=SkeletonDefinition.RIGHT_LEG;
        else{original.call(part,scale);return;}
        if(!PuppetArmourers.begin(bone,null,0,0)){original.call(part,scale);return;}
        try{PuppetArmourers.renderPaint(part,scale);}finally{PuppetArmourers.end();}
    }
}
