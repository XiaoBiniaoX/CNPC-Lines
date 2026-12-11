package top.cnpclines.mixin;

import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.cnpclines.puppet.*;

/** Inline target protocol; external storage integration remains a separate adapter. */
@Mixin(value=EntityNPCInterface.class,remap=false)
public abstract class PuppetDataMixin implements PuppetState.Access {
    @Unique private PuppetState cnpclines$state=new PuppetState();
    public PuppetState cnpclines$puppet(){return cnpclines$state;}
    public void cnpclines$puppet(PuppetState state){cnpclines$state=state;}
    @Inject(method={"writeEntityToNBT(Lnet/minecraft/nbt/NBTTagCompound;)V","func_70014_b(Lnet/minecraft/nbt/NBTTagCompound;)V"},at=@At("TAIL"),require=1)
    private void cnpclines$save(NBTTagCompound root,CallbackInfo ci){PuppetStorage.save(cnpclines$state,root);}
    @Inject(method={"readEntityFromNBT(Lnet/minecraft/nbt/NBTTagCompound;)V","func_70037_a(Lnet/minecraft/nbt/NBTTagCompound;)V"},at=@At("TAIL"),require=1)
    private void cnpclines$load(NBTTagCompound root,CallbackInfo ci){cnpclines$state=PuppetStorage.load(root);}
    @Inject(method="writeSpawnData()Lnet/minecraft/nbt/NBTTagCompound;",at=@At("RETURN"),require=1)
    private void cnpclines$spawn(CallbackInfoReturnable<NBTTagCompound> ci){PuppetNbt.writeSpawn(cnpclines$state,ci.getReturnValue());}
    @Inject(method="readSpawnData(Lnet/minecraft/nbt/NBTTagCompound;)V",at=@At("TAIL"),require=1)
    private void cnpclines$receive(NBTTagCompound root,CallbackInfo ci){EntityNPCInterface npc=(EntityNPCInterface)(Object)this;cnpclines$state=PuppetNbt.readSpawn(root,npc.world.getTotalWorldTime());}
    @Inject(method={"onUpdate()V","func_70071_h_()V"},at=@At("TAIL"),require=1)
    private void cnpclines$tick(CallbackInfo ci){EntityNPCInterface npc=(EntityNPCInterface)(Object)this;PuppetRuntime.tick(npc,cnpclines$state,npc.world.getTotalWorldTime());}
}
