package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.puppet.client.PuppetClient;

/** Applies the shared rig to native armor parts for preview and enabled world NPCs. */
@Mixin(HumanoidArmorLayer.class)
public abstract class PuppetArmorMixin {
    @Shadow(remap=false)
    protected abstract Model getArmorModelHook(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> model);

    @Inject(method="renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",at=@At("HEAD"))
    private void cnpclines$slot(PoseStack stack,MultiBufferSource buffers,LivingEntity entity,EquipmentSlot slot,int light,HumanoidModel<?> model,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci) {
        PuppetClient.armorSlot=slot;
    }

    @Redirect(method="renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;getArmorModelHook(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/client/model/HumanoidModel;)Lnet/minecraft/client/model/Model;",remap=false))
    private Model cnpclines$model(HumanoidArmorLayer<?,?,?> layer,LivingEntity entity,ItemStack item,EquipmentSlot slot,HumanoidModel<?> fallback) {
        Model model=getArmorModelHook(entity,item,slot,fallback);
        if(entity instanceof EntityCustomNpc npc&&PuppetClient.rig(npc)!=null) {
            PuppetClient.armorSlot=slot;
            PuppetClient.armorModel=model instanceof HumanoidModel<?> humanoid?humanoid:null;
        }
        return model;
    }
    @Inject(method="renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",at=@At("HEAD"))
    private void cnpclines$texture(PoseStack stack,MultiBufferSource buffers,int light,Model model,int color,ResourceLocation texture,CallbackInfo ci) {
        if(PuppetClient.armorModel!=null)PuppetClient.armorTexture=texture;
    }
    @Inject(method="renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",at=@At("RETURN"))
    private void cnpclines$clear(PoseStack stack,MultiBufferSource buffers,LivingEntity entity,EquipmentSlot slot,int light,HumanoidModel<?> model,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci) {
        PuppetClient.armorSlot=null;PuppetClient.armorModel=null;PuppetClient.armorTexture=null;
    }
}
