package top.cnpclines.mixin.client;

import net.minecraft.client.model.*;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetClient;

@Mixin(LayerArmorBase.class)
public abstract class PuppetArmorMixin {
    @Shadow(remap=false) protected abstract ModelBase getArmorModelHook(EntityLivingBase entity,ItemStack stack,EntityEquipmentSlot slot,ModelBase model);
    @Inject(method="renderArmorLayer",at=@At("HEAD"),require=1)
    private void cnpclines$slot(EntityLivingBase entity,float swing,float amount,float partial,float age,float yaw,float pitch,float scale,EntityEquipmentSlot slot,CallbackInfo ci){PuppetClient.armorSlot=slot;}
    @Inject(method="renderArmorLayer",at=@At("RETURN"),require=1)
    private void cnpclines$clear(EntityLivingBase entity,float swing,float amount,float partial,float age,float yaw,float pitch,float scale,EntityEquipmentSlot slot,CallbackInfo ci){PuppetClient.armorSlot=null;PuppetClient.armorModel=null;PuppetClient.armorTexture=null;}
    @Redirect(method="renderArmorLayer",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/layers/LayerArmorBase;getArmorModelHook(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/inventory/EntityEquipmentSlot;Lnet/minecraft/client/model/ModelBase;)Lnet/minecraft/client/model/ModelBase;",remap=false),require=1)
    private ModelBase cnpclines$model(LayerArmorBase layer,EntityLivingBase entity,ItemStack item,EntityEquipmentSlot slot,ModelBase fallback){ModelBase model=getArmorModelHook(entity,item,slot,fallback);PuppetClient.armorModel=model instanceof ModelBiped?(ModelBiped)model:null;if(PuppetClient.viewport!=null)PuppetClient.armorTexture=layer.getArmorResource(entity,item,slot,null);return model;}
}
