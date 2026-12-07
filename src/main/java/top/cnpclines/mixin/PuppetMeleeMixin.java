package top.cnpclines.mixin;

import noppes.npcs.EventHooks;
import noppes.npcs.api.event.NpcEvent;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.PuppetBehaviors;

@Mixin(value=EventHooks.class,remap=false)
public abstract class PuppetMeleeMixin {
    @Inject(method="onNPCAttacksMelee",at=@At("RETURN"))
    private static void cnpclines$attempt(EntityNPCInterface npc,NpcEvent.MeleeAttackEvent event,CallbackInfoReturnable<Boolean> ci) {
        PuppetBehaviors.melee(npc,ci.getReturnValue());
    }
}
