package top.cnpclines.mixin.client;

import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetClient;

@Mixin(LayerHeldItem.class)
public abstract class PuppetHeldItemMixin {
    @Inject(method="translateToHand",at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$hand(EnumHandSide arm,CallbackInfo ci){
        if(PuppetClient.translateHand(arm))ci.cancel();
    }
    @Redirect(method="renderHeldItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V"),require=1)
    private void cnpclines$item(ItemRenderer renderer,EntityLivingBase entity,ItemStack item,ItemCameraTransforms.TransformType type,boolean left){
        PuppetClient.renderHeldItem(renderer,entity,item,type,left);
    }
}
