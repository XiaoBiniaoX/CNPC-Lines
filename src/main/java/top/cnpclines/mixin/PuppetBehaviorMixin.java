package top.cnpclines.mixin;

import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.EntityProjectile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.PuppetBehaviors;

@Mixin(value=EntityNPCInterface.class,remap=false)
public abstract class PuppetBehaviorMixin {
    @Inject(method="shoot(DDDILnet/minecraft/world/item/ItemStack;Z)Lnoppes/npcs/entity/EntityProjectile;",at=@At("RETURN"))
    private void cnpclines$projectile(double x,double y,double z,int accuracy,ItemStack stack,boolean indirect,CallbackInfoReturnable<EntityProjectile> ci) {
        var npc=(EntityNPCInterface)(Object)this;var projectile=ci.getReturnValue();
        if(!npc.level().isClientSide&&projectile!=null&&npc.level().getEntity(projectile.getId())==projectile)PuppetBehaviors.projectile(npc);
    }
}
