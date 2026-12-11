package top.cnpclines.mixin;

import net.minecraft.item.ItemStack;
import noppes.npcs.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.PuppetBehaviors;

@Mixin(value=EntityNPCInterface.class,remap=false)
public abstract class PuppetBehaviorMixin {
    @Inject(method="shoot(DDDILnet/minecraft/item/ItemStack;Z)Lnoppes/npcs/entity/EntityProjectile;",at=@At("RETURN"),require=1)
    private void cnpclines$projectile(double x,double y,double z,int accuracy,ItemStack stack,boolean indirect,CallbackInfoReturnable<EntityProjectile> ci){EntityNPCInterface npc=(EntityNPCInterface)(Object)this;EntityProjectile projectile=ci.getReturnValue();if(!npc.world.isRemote&&projectile!=null&&npc.world.getEntityByID(projectile.getEntityId())==projectile)PuppetBehaviors.projectile(npc);}
}
