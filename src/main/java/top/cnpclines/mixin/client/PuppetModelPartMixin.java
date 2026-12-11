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

@Mixin(value=ModelPart.class,priority=900)
public abstract class PuppetModelPartMixin {
    @Shadow @Final private Map<String,ModelPart> children;

    // Mixin 0.8.5 inserts same-HEAD callbacks in ascending priority: run before Oculus's 1000.
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",at=@At("HEAD"),cancellable=true)
    private void cnpclines$render(PoseStack stack,VertexConsumer out,int light,int overlay,float r,float g,float b,float a,CallbackInfo ci) {
        ModelPart p=(ModelPart)(Object)this;
        if(top.cnpclines.client.NpcSkinLayers.render(p,stack,out,light,overlay,r,g,b,a)){ci.cancel();return;}
        var part=PuppetClient.part(p);
        if(part==null)return;
        ci.cancel();
        if(PuppetClient.viewport!=null) {
            PuppetClient.viewport.projectSkeleton(stack.last(),part.rig());
            if(PuppetClient.viewport.hidden(part.bone())||PuppetClient.viewport.hidden(part.node()))return;
        }
        if(!p.visible)return;
        stack.pushPose();
        try {
            PuppetClient.transform(part,stack);
            if(!p.skipDraw)PuppetMesh.render(part,stack.last(),out,light,overlay,r,g,b,a);
            for(var child:children.values())child.render(stack,out,light,overlay,r,g,b,a);
        } finally {
            stack.popPose();
        }
    }
}
