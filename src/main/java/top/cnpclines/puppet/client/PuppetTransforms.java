package top.cnpclines.puppet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.SkeletonPose;

/** Shared by skin meshes and layers that attach without calling ModelPart.render. */
public final class PuppetTransforms {
    public static void apply(PoseStack stack,ModelPart model,SkeletonPose rig,SkeletonDefinition bone,boolean slim) {
        // Both hat renderers inherit the native head height/scale BEFORE the hat's own pose.
        var owner=bone==SkeletonDefinition.HAT?SkeletonDefinition.HEAD:bone;
        var pose=rig.get(owner);
        stack.mulPose(new Matrix4f().scaling(1/16f).mul(rig.parent(owner)).scale(16));
        float[] before={model.x,model.y,model.z,model.xRot,model.yRot,model.zRot,model.xScale,model.yScale,model.zScale};
        try {
            model.x=owner.x+pose.px()+pose.ox();model.y=owner.y(slim)+pose.py()+pose.oy();model.z=owner.z+pose.pz()+pose.oz();
            model.xRot=SkeletonPose.rad(pose.x());model.yRot=SkeletonPose.rad(pose.y());model.zRot=SkeletonPose.rad(pose.z());
            model.xScale*=pose.sx();model.yScale*=pose.sy();model.zScale*=pose.sz();
            // Retain CNPC's config translation/scale hooks (including leg/body height compensation).
            model.translateAndRotate(stack);
        } finally {
            model.x=before[0];model.y=before[1];model.z=before[2];model.xRot=before[3];model.yRot=before[4];model.zRot=before[5];
            model.xScale=before[6];model.yScale=before[7];model.zScale=before[8];
        }
        if(bone==SkeletonDefinition.HAT) {
            var hat=new Matrix4f();SkeletonPose.local(hat,0,0,0,rig.get(bone));
            stack.mulPose(new Matrix4f().scaling(1/16f).mul(hat).scale(16));
        }
    }
    private PuppetTransforms() {}
}
