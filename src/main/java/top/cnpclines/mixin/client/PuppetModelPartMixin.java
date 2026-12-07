package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetMesh;
import top.cnpclines.puppet.client.PuppetClient;
import top.cnpclines.puppet.client.PuppetTransforms;

@Mixin(value=ModelPart.class,priority=900)
public abstract class PuppetModelPartMixin {
    @Shadow @Final private Map<String,ModelPart> children;

// The scoped preview and enabled world NPCs share exactly the same rig interception.
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",at=@At("HEAD"),cancellable=true)
    private void cnpclines$render(PoseStack stack,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci) {
        ModelPart p=(ModelPart)(Object)this;
        var part=PuppetClient.part(p);
        if(part==null)return;
        ci.cancel();
        if(PuppetClient.viewport!=null&&part.rig()==PuppetClient.previewSkeleton) {
            PuppetClient.viewport.projectSkeleton(stack.last(),part.rig());
            if(PuppetClient.viewport.hidden(part.bone())||PuppetClient.viewport.hidden(part.node()))return;
        }
        if(!p.visible)return;
        stack.pushPose();
        try {
            PuppetTransforms.apply(stack,p,part.rig(),part.bone(),part.slim());
            if(part.attachment()!=null) {
                var transform=new org.joml.Matrix4f();top.cnpclines.puppet.SkeletonPose.local(transform,0,0,0,part.rig().get(part.attachment()));
                stack.mulPose(new org.joml.Matrix4f().scaling(1/16f).mul(transform).scale(16));
            }
            if(!p.skipDraw)PuppetMesh.render(part,stack.last(),out,light,overlay,color);
            for(var child:children.values())child.render(stack,out,light,overlay,color);
        } finally {
            stack.popPose();
        }
    }
}
