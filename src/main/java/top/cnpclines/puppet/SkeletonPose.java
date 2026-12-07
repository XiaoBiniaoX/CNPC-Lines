package top.cnpclines.puppet;

import java.util.EnumMap;
import org.joml.Matrix4f;
import top.cnpclines.puppet.PuppetAnimation.Pose;

/** One evaluated pose shared by world/preview. Matrices use native pixels, not world blocks. */
public final class SkeletonPose {
    private final EnumMap<SkeletonDefinition,Pose> poses=new EnumMap<>(SkeletonDefinition.class);
    private final EnumMap<SkeletonDefinition,Matrix4f> matrices=new EnumMap<>(SkeletonDefinition.class);
    private final EnumMap<SkeletonDefinition,Matrix4f> skin=new EnumMap<>(SkeletonDefinition.class);
    private final EnumMap<SkeletonDefinition,Matrix4f> ends=new EnumMap<>(SkeletonDefinition.class);

    public SkeletonPose(PuppetAnimation.Clip clip,double tick,boolean stopped,boolean slim) {
        this(clip,tick,stopped,slim,false);
    }
    public SkeletonPose(PuppetAnimation.Clip clip,double tick,boolean stopped,boolean slim,boolean leftHand) {
        this(bone->stopped?Pose.BIND:clip.evaluate(bone.id,tick),slim,leftHand);
    }
    public SkeletonPose(java.util.function.Function<SkeletonDefinition,Pose> evaluate,boolean slim) {
        this(evaluate,slim,false);
    }
    public SkeletonPose(java.util.function.Function<SkeletonDefinition,Pose> evaluate,boolean slim,boolean leftHand) {
        for(var bone:SkeletonDefinition.values())poses.put(bone,evaluate.apply(bone));
        for(var bone:SkeletonDefinition.values()) {
            if(!bone.bendable)continue;
            Pose pose=get(bone),joint=get(bone.joint());
            float pivot=bone.minY()+12*pose.bendPosition();
            Matrix4f deformation=new Matrix4f().translate(0,pivot,0);
            if(bone==SkeletonDefinition.TORSO) {
                Pose side=get(SkeletonDefinition.WAIST_SIDE);
                local(deformation,0,0,0,joint.with(0,joint.x()+joint.bend()+pose.bend())
                    .with(1,joint.y()+joint.twist()+pose.twist()).with(2,joint.z()+pose.sideBend()));
                local(deformation,0,0,0,side.with(2,side.z()+side.sideBend()+side.bend()));
            } else {
                local(deformation,0,0,0,joint.with(0,joint.x()+joint.bend()+pose.bend())
                    .with(1,joint.y()+joint.twist()+pose.twist()).with(2,joint.z()+joint.sideBend()));
            }
            deformation.translate(0,-pivot,0);skin.put(bone,deformation);
            if(bone!=SkeletonDefinition.TORSO) {
                SkeletonDefinition end=bone.end();
                Matrix4f tip=new Matrix4f(deformation).translate(0,bone.minY()+12,0);
                local(tip,0,0,0,get(end));tip.translate(0,-bone.minY()-12,0);ends.put(bone,tip);
            }
        }
        for(var bone:SkeletonDefinition.values()) {
            Matrix4f matrix=new Matrix4f();
            if(bone.parent!=null)matrix.set(matrices.get(bone.parent(leftHand)));
            // Upper body follows the upper waist skin matrix; legs remain attached to the pelvis.
            if(bone.parent==SkeletonDefinition.TORSO&&(bone==SkeletonDefinition.HEAD||bone==SkeletonDefinition.LEFT_ARM||bone==SkeletonDefinition.RIGHT_ARM))
                matrix.mul(skin.get(SkeletonDefinition.TORSO));
            Pose pose=get(bone);
            if(bone.attachment())local(matrix,0,0,0,pose);
            else if(bone==SkeletonDefinition.WAIST)matrix.mul(skin.get(SkeletonDefinition.TORSO)).translate(0,12*get(SkeletonDefinition.TORSO).bendPosition(),0);
            else if(bone==SkeletonDefinition.WAIST_SIDE) { /* both waist controls act at the same pivot */ }
            else if(bone.parent!=null&&bone.parent.bendable&&bone!=SkeletonDefinition.HEAD&&bone!=SkeletonDefinition.LEFT_ARM&&bone!=SkeletonDefinition.RIGHT_ARM&&bone!=SkeletonDefinition.LEFT_LEG&&bone!=SkeletonDefinition.RIGHT_LEG) {
                matrix.mul(skin.get(bone.parent)).translate(0,bone.parent.minY()+12*get(bone.parent).bendPosition(),0);
            } else if(bone==SkeletonDefinition.RIGHT_HAND||bone==SkeletonDefinition.LEFT_HAND||bone==SkeletonDefinition.RIGHT_FOOT||bone==SkeletonDefinition.LEFT_FOOT) {
                SkeletonDefinition limb=bone.parent.parent;
                matrix.set(matrices.get(limb)).mul(ends.get(limb)).translate(0,limb.minY()+12,0);
            } else local(matrix,bone.x,bone.y(slim),bone.z,pose);
            matrices.put(bone,matrix);
        }
    }
    public Pose get(SkeletonDefinition bone) {return poses.get(bone);}
    public Matrix4f matrix(SkeletonDefinition bone) {return matrices.get(bone);}
    public Matrix4f skin(SkeletonDefinition bone) {return skin.get(bone);}
    public Matrix4f endSkin(SkeletonDefinition bone) {return ends.get(bone);}
    public Matrix4f parent(SkeletonDefinition bone) {
        if(bone==SkeletonDefinition.TORSO)return matrix(SkeletonDefinition.ROOT);
        if(bone==SkeletonDefinition.HAT)return matrix(SkeletonDefinition.HEAD);
        Matrix4f result=new Matrix4f(matrix(SkeletonDefinition.TORSO));
        if(bone==SkeletonDefinition.HEAD||bone==SkeletonDefinition.LEFT_ARM||bone==SkeletonDefinition.RIGHT_ARM)
            result.mul(skin.get(SkeletonDefinition.TORSO));
        return result;
    }
    public static void local(Matrix4f matrix,float x,float y,float z,Pose pose) {
        matrix.translate(x+pose.px()+pose.ox(),y+pose.py()+pose.oy(),z+pose.pz()+pose.oz())
            .rotateZ(rad(pose.z())).rotateY(rad(pose.y())).rotateX(rad(pose.x()))
            .scale(pose.sx(),pose.sy(),pose.sz());
    }
    public static float rad(float angle) {return (float)Math.toRadians(angle%360);}
}
