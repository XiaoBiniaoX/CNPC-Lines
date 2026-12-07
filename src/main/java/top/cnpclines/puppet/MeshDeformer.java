package top.cnpclines.puppet;

import org.joml.Vector3f;

/** Two-bone linear blend skinning in model pixels. No Minecraft/client classes or NBT. */
public final class MeshDeformer {
    public static final String ROOT="root", TORSO="torso", ARM="right_arm", ELBOW="right_elbow";

    public static Vector3f deform(float x,float y,float z,PuppetAnimation.Pose pose,Vector3f out) {
        float pivot=-2+12*pose.bendPosition();
        float width=12*pose.distribution();
        float w=Math.max(0,Math.min(1,(y-pivot)/width+.5f));
        w=w*w*(3-2*w);
        // The elbow is a child of the arm. Its skin matrix is current * inverse(bind).
        double bend=Math.toRadians(pose.bend()%360), twist=Math.toRadians(pose.twist()%360);
        double cb=Math.cos(bend), sb=Math.sin(bend), ct=Math.cos(twist), st=Math.sin(twist);
        float localY=y-pivot;
        float by=(float)(localY*cb-z*sb), bz=(float)(localY*sb+z*cb);
        float bx=(float)(x*ct+bz*st); bz=(float)(-x*st+bz*ct);
        return out.set(x+(bx-x)*w,y+(by+pivot-y)*w,z+(bz-z)*w);
    }
    /** Shared weighted skinning, with upper-body weights reversed around the waist. No per-vertex allocations. */
    public static Vector3f deform(float x,float y,float z,SkeletonDefinition bone,SkeletonPose rig,Vector3f out) {
        if(!bone.bendable)return out.set(x,y,z);
        var pose=rig.get(bone);float w=(y-bone.minY()-12*pose.bendPosition())/(12*pose.distribution())+.5f;
        w=Math.max(0,Math.min(1,w));w=w*w*(3-2*w);
        if(bone==SkeletonDefinition.TORSO)w=1-w;
        rig.skin(bone).transformPosition(out.set(x,y,z));
        float bx=x+(out.x-x)*w,by=y+(out.y-y)*w,bz=z+(out.z-z)*w;
        if(rig.endSkin(bone)!=null) {
            float ew=Math.max(0,Math.min(1,(y-bone.minY()-9)/3));ew=ew*ew*(3-2*ew);
            rig.endSkin(bone).transformPosition(out.set(x,y,z));
            return out.set(bx+(out.x-bx)*ew,by+(out.y-by)*ew,bz+(out.z-bz)*ew);
        }
        return out.set(bx,by,bz);
    }
    private MeshDeformer() {}
}
