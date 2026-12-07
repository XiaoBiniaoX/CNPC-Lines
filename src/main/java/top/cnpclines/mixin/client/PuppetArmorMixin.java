package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetClient;

/** Scope actual humanoid armor parts for all texture, trim and glint passes. */
@Mixin(HumanoidArmorLayer.class)
public abstract class PuppetArmorMixin {
    @Shadow(remap=false)
    protected abstract Model getArmorModelHook(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> model);

    @Inject(method="renderArmorPiece",at=@At("HEAD"))
    private void cnpclines$slot(PoseStack stack,MultiBufferSource buffers,LivingEntity entity,EquipmentSlot slot,int light,HumanoidModel<?> model,CallbackInfo ci) {
        PuppetClient.armorSlot=slot;
    }
    @Inject(method="renderArmorPiece",at=@At("RETURN"))
    private void cnpclines$clear(PoseStack stack,MultiBufferSource buffers,LivingEntity entity,EquipmentSlot slot,int light,HumanoidModel<?> model,CallbackInfo ci) {
        PuppetClient.armorSlot=null;PuppetClient.armorModel=null;PuppetClient.armorTexture=null;
    }
    @Redirect(method="renderArmorPiece",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;getArmorModelHook(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/client/model/HumanoidModel;)Lnet/minecraft/client/model/Model;",remap=false))
    private Model cnpclines$model(HumanoidArmorLayer<?,?,?> layer,LivingEntity entity,ItemStack item,EquipmentSlot slot,HumanoidModel<?> fallback) {
        Model model=getArmorModelHook(entity,item,slot,fallback);
        PuppetClient.armorModel=model instanceof HumanoidModel<?> humanoid?humanoid:null;
        if(PuppetClient.viewport!=null)PuppetClient.armorTexture=layer.getArmorResource(entity,item,slot,null);
        return model;
    }
}
