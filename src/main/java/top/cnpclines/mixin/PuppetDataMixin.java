package top.cnpclines.mixin;

import net.minecraft.nbt.CompoundTag;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpclines.puppet.PuppetNbt;
import top.cnpclines.puppet.PuppetState;
import top.cnpclines.puppet.PuppetStorage;

/** 磁盘/克隆经 CNPCPlus 分离 API；生成包只发送内联协议，不发送磁盘引用。 */
@Mixin(value=EntityNPCInterface.class,remap=false)
public abstract class PuppetDataMixin implements PuppetState.Access {
    @Unique private PuppetState cnpclines$state=new PuppetState();
    public PuppetState cnpclines$puppet() { return cnpclines$state; }
    public void cnpclines$puppet(PuppetState state) { cnpclines$state=state; }

    // Native overrides use Mojmap in development and SRG in production; exactly one selector applies.
    @Inject(method={"addAdditionalSaveData","m_7380_"},at=@At("TAIL"),require=1)
    private void cnpclines$save(CompoundTag root,CallbackInfo ci) {
        PuppetStorage.save((EntityNPCInterface)(Object)this,cnpclines$state,root);
    }
    @Inject(method={"readAdditionalSaveData","m_7378_"},at=@At("TAIL"),require=1)
    private void cnpclines$load(CompoundTag root,CallbackInfo ci) {
        cnpclines$state=PuppetStorage.load((EntityNPCInterface)(Object)this,root);
    }
    @Inject(method="writeSpawnData()Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"))
    private void cnpclines$spawn(CallbackInfoReturnable<CompoundTag> ci) {
        PuppetNbt.writeSpawn(cnpclines$state,ci.getReturnValue());
    }
    @Inject(method="readSpawnData(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("TAIL"))
    private void cnpclines$receive(CompoundTag root,CallbackInfo ci) {
        EntityNPCInterface npc=(EntityNPCInterface)(Object)this;
        cnpclines$state=PuppetNbt.readSpawn(root,npc.level().getGameTime());
    }
    @Inject(method={"tick","m_8119_"},at=@At("TAIL"),require=1)
    private void cnpclines$tick(CallbackInfo ci) {
        EntityNPCInterface npc=(EntityNPCInterface)(Object)this;
        top.cnpclines.puppet.PuppetRuntime.tick(npc,cnpclines$state,npc.level().getGameTime());
    }
}
