package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.FloatBuffer;
import moe.plushie.armourers_workshop.api.core.math.IPoseStack;
import moe.plushie.armourers_workshop.core.math.OpenMatrix3f;
import moe.plushie.armourers_workshop.core.math.OpenMatrix4f;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetClient;
import top.cnpclines.puppet.client.PuppetTransforms;

/** Supplies the same complete parent/local/native transform used by the puppet skin. */
@Mixin(targets="moe.plushie.armourers_workshop.compat.client.entity.model.AbstractModelPartHolder",remap=false)
public abstract class ArmourersModelPartMixin {
    @Shadow @Final private ModelPart modelPart;

    @Inject(method="transform",at=@At("HEAD"),cancellable=true)
    private void cnpclines$puppetTransform(IPoseStack target,CallbackInfo ci) {
        var part=PuppetClient.part(modelPart);if(part==null)return;
        PoseStack stack=new PoseStack();
        PuppetTransforms.apply(stack,modelPart,part.rig(),part.bone(),part.slim());
        // JOML's native buffer writer requires direct memory; export through arrays instead.
        float[] position=new float[16],normal=new float[9];
        new Matrix4f().scaling(16).mul(stack.last().pose()).scale(1/16f).get(position);
        stack.last().normal().get(normal);
        target.multiply(new OpenMatrix4f(FloatBuffer.wrap(position)));
        target.multiply(new OpenMatrix3f(FloatBuffer.wrap(normal)));
        ci.cancel();
    }
}
