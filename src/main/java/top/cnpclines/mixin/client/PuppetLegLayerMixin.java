package top.cnpclines.mixin.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import noppes.npcs.client.layer.LayerInterface;
import noppes.npcs.client.layer.LayerLegs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.*;

@Mixin(value=LayerLegs.class,remap=false)
public abstract class PuppetLegLayerMixin extends LayerInterface {
    public PuppetLegLayerMixin(RenderLiving render){super(render);}
    @Inject(method="render",at=@At("HEAD"),require=1)
    private void cnpclines$hips(float swing,float amount,float age,float yaw,float pitch,float scale,CallbackInfo ci){
        PuppetClient.Part part=PuppetClient.part(model.bipedBody);if(part!=null)PuppetMesh.multiply(part.rig().matrix(SkeletonDefinition.TORSO),scale);
    }
}
