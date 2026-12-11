package top.cnpclines.puppet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import moe.plushie.armourers_workshop.api.client.IGraphicsElement;
import moe.plushie.armourers_workshop.api.client.IGraphicsRenderable;
import moe.plushie.armourers_workshop.api.client.IRenderType;
import moe.plushie.armourers_workshop.api.client.IVertexConsumer;
import moe.plushie.armourers_workshop.api.client.IVertexFormat;
import moe.plushie.armourers_workshop.api.core.math.IPoseStack;
import moe.plushie.armourers_workshop.core.client.bake.BakedArmature;
import moe.plushie.armourers_workshop.core.client.bake.BakedGeometryFace;
import moe.plushie.armourers_workshop.core.client.bake.BakedGeometryQuads;
import moe.plushie.armourers_workshop.core.client.bake.BakedSkin;
import moe.plushie.armourers_workshop.core.client.bake.BakedSkinPart;
import moe.plushie.armourers_workshop.core.client.other.ConcurrentRenderingContext;
import moe.plushie.armourers_workshop.core.client.texture.SmartTexture;
import moe.plushie.armourers_workshop.core.math.OpenPoseStack;
import moe.plushie.armourers_workshop.core.skin.part.SkinPartTypes;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintScheme;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import top.cnpclines.puppet.MeshDeformer;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.SkeletonPose;

/** AW 3.4's dynamic face route, with skinning in the same local pixels as the NPC mesh. */
public final class PuppetWorkshop {
    public static int render(BakedSkin skin,SkinPaintScheme scheme,BakedArmature armature,
            ConcurrentRenderingContext context,PuppetClient.Workshop frame) {
        int count=0;
        var identity=new Matrix4f();
        for(var part:skin.parts()) {
            var joint=armature.jointByPart(part);
            var transform=armature.transformByPart(part);
            if(joint==null||transform==null)continue;
            String name=joint.name();
            SkeletonDefinition bone=switch(name) {
                case "Head","Hat" -> SkeletonDefinition.HEAD;
                case "Chest","Torso","Skirt","Wing_L","Wing_R","Phalanx_L","Phalanx_R","Backpack" -> SkeletonDefinition.TORSO;
                case "Arm_L","Hand_L" -> SkeletonDefinition.LEFT_ARM;
                case "Arm_R","Hand_R" -> SkeletonDefinition.RIGHT_ARM;
                case "Thigh_L","Leg_L","Foot_L" -> SkeletonDefinition.LEFT_LEG;
                case "Thigh_R","Leg_R","Foot_R" -> SkeletonDefinition.RIGHT_LEG;
                default -> null;
            };
            var local=new OpenPoseStack();
            transform.apply(local);
            var placement=new Matrix4f();
            boolean bend=bone!=null&&bone.bendable&&(!frame.rig().skin(bone).equals(identity,1e-6f)
                ||frame.rig().endSkin(bone)!=null&&!frame.rig().endSkin(bone).equals(identity,1e-6f));
            if(bone!=null) {
                var model=frame.model();
                ModelPart nativePart=switch(bone) {
                    case HEAD -> model.head;case TORSO -> model.body;
                    case LEFT_ARM -> model.leftArm;case RIGHT_ARM -> model.rightArm;
                    case LEFT_LEG -> model.leftLeg;case RIGHT_LEG -> model.rightLeg;
                    default -> throw new IllegalStateException(bone.id);
                };
                var baseType=switch(bone) {
                    case HEAD -> SkinPartTypes.BIPPED_HEAD;case TORSO -> SkinPartTypes.BIPPED_CHEST;
                    case LEFT_ARM -> SkinPartTypes.BIPPED_LEFT_ARM;case RIGHT_ARM -> SkinPartTypes.BIPPED_RIGHT_ARM;
                    case LEFT_LEG -> SkinPartTypes.BIPPED_LEFT_THIGH;case RIGHT_LEG -> SkinPartTypes.BIPPED_RIGHT_THIGH;
                    default -> throw new IllegalStateException(bone.id);
                };
                // Use AW's actual base joint, including its bound model, rather than assuming field identity.
                // Its lower arm/leg/torso partitions retain their 4/6 pixel offsets in this residual matrix.
                // JOML's Unsafe path requires direct buffers; heap buffers can terminate the JVM.
                try(var memory=MemoryStack.stackPush()) {
                    var base=new OpenPoseStack();
                    armature.transformByType(baseType).apply(base);
                    var values=memory.mallocFloat(16);
                    base.last().pose().store(values);
                    var nativeInverse=new Matrix4f(values).invert();
                    // The default humanoid transformer leaves Hat unbound; it inherits the puppet head.
                    if(name.equals("Hat"))local.last().set(base.last());
                    local.last().pose().store(values);
                    nativeInverse.mul(new Matrix4f(values)).get(values);
                    local.last().pose().load(values);
                    var nativeNormal=new Matrix3f(nativeInverse).invert().transpose();
                    var normals=memory.mallocFloat(9);
                    nativeNormal.get(normals);local.last().normal().load(normals);
                }
                var stack=new PoseStack();
                PuppetClient.transform(new PuppetClient.Part(frame.rig(),bone,frame.slim(),false,nativePart),stack);
                placement.scaling(16).mul(stack.last().pose()).scale(1/16f);
                if(name.equals("Hat"))SkeletonPose.local(placement,0,0,0,frame.rig().get(SkeletonDefinition.HAT));
                if(name.equals("Wing_L")||name.equals("Wing_R")||name.equals("Phalanx_L")||name.equals("Phalanx_R")||name.equals("Backpack")) {
                    placement.mul(frame.rig().skin(SkeletonDefinition.TORSO));bend=false;
                }
                if(name.equals("Skirt"))bend=false;
            }
            part.transform().apply(local);
            draw(part,scheme,context,frame.rig(),bone,bend,placement,local);
            if(part.isVisible())count++;
        }
        return count;
    }

    private static void draw(BakedSkinPart part,SkinPaintScheme scheme,ConcurrentRenderingContext context,
            SkeletonPose rig,SkeletonDefinition bone,boolean bend,Matrix4f placement,OpenPoseStack local) {
        if(part.isVisible()) {
            int light=context.lightmap(),overlay=context.overlay(),outline=context.outlineColor();
            part.quads().forEach((type,quads)->{
                context.draw(new Faces(type,quads,part,scheme,light,overlay,0,rig,bone,bend,placement,local.copy()));
                if((outline>>>24)!=0)type.outline().ifPresent(outlineType->context.draw(
                    new Faces(outlineType,quads,part,scheme,light,overlay,outline,rig,bone,bend,placement,local.copy())));
            });
        }
        for(var child:part.children()) {
            var childLocal=local.copy();child.transform().apply(childLocal);
            draw(child,scheme,context,rig,bone,bend,placement,childLocal);
        }
    }

    private record Faces(IRenderType renderType,BakedGeometryQuads.CompressedList<BakedGeometryFace> quads,
            BakedSkinPart part,SkinPaintScheme scheme,int light,int overlay,int outline,SkeletonPose rig,
            SkeletonDefinition bone,boolean bend,Matrix4f placement,OpenPoseStack local)
            implements IGraphicsElement,IGraphicsRenderable {
        @Override public void render(IPoseStack.Pose pose,IVertexConsumer builder) {
            var texture=SmartTexture.of(renderType);
            if(texture!=null)texture.retain();
            try {
                // AW emits dynamic vertices synchronously, even when its GPU upload is deferred.
                var viewport=outline==0&&bone!=null?PuppetClient.viewport:null;
                var location=viewport!=null&&texture!=null?new ResourceLocation(texture.location().namespace(),texture.location().path()):null;
                var consumer=new Skinning(builder,pose,placement,rig,bone,bend,
                    renderType.format().mode()==IVertexFormat.Mode.TRIANGLES?3:4,light,overlay,outline,viewport,location);
                quads.forEach((transform,faces)->{
                    local.pushPose();
                    try {
                        transform.apply(local);
                        for(var face:faces)face.render(part,scheme,light,overlay,local,consumer);
                    } finally {local.popPose();}
                });
            } finally {if(texture!=null)texture.release();}
        }
    }

    /** Capture complete primitives so long textured faces bend as well as voxel faces. */
    private static final class Skinning implements IVertexConsumer {
        private final IVertexConsumer out;
        private final IPoseStack.Pose pose;
        private final Matrix4f placement;
        private final Matrix3f normals;
        private final SkeletonPose rig;
        private final SkeletonDefinition bone;
        private final boolean bend;
        private final int size,light,overlay,outline;
        private final PuppetWorkbench viewport;
        private final ResourceLocation texture;
        private final float[][] vertices=new float[4][12];
        private final float[][] work=new float[4][12];
        private final Vector3f[] positions={new Vector3f(),new Vector3f(),new Vector3f(),new Vector3f()};
        private final Vector3f normal=new Vector3f(),edge=new Vector3f();
        private final float[] point=new float[4];
        private int index;

        Skinning(IVertexConsumer out,IPoseStack.Pose pose,Matrix4f placement,SkeletonPose rig,
                SkeletonDefinition bone,boolean bend,int size,int light,int overlay,int outline,PuppetWorkbench viewport,ResourceLocation texture) {
            this.out=out;this.pose=pose;this.placement=placement;this.normals=new Matrix3f(placement).invert().transpose();
            this.rig=rig;this.bone=bone;this.bend=bend;this.size=size;this.light=light;this.overlay=overlay;this.outline=outline;
            this.viewport=viewport;this.texture=texture;
        }
        @Override public IVertexConsumer vertex(float x,float y,float z){var v=vertices[index];v[0]=x;v[1]=y;v[2]=z;return this;}
        @Override public IVertexConsumer color(int r,int g,int b,int a){var v=vertices[index];v[3]=r;v[4]=g;v[5]=b;v[6]=a;return this;}
        @Override public IVertexConsumer uv(float u,float v){vertices[index][7]=u;vertices[index][8]=v;return this;}
        @Override public IVertexConsumer normal(float x,float y,float z){var v=vertices[index];v[9]=x;v[10]=y;v[11]=z;return this;}
        @Override public IVertexConsumer overlayCoords(int u,int v){return this;}
        @Override public IVertexConsumer uv2(int u,int v){return this;}
        @Override public void endVertex() {
            if(++index<size)return;
            index=0;
            float min=vertices[0][1],max=min;
            for(int i=1;i<size;i++){min=Math.min(min,vertices[i][1]);max=Math.max(max,vertices[i][1]);}
            int steps=bend?Math.min(24,Math.max(1,(int)Math.ceil((max-min)*2))):1;
            if(size==4) {
                if(Math.abs(vertices[0][1]-vertices[1][1])>Math.abs(vertices[0][1]-vertices[3][1])) {
                    var first=vertices[0];vertices[0]=vertices[1];vertices[1]=vertices[2];vertices[2]=vertices[3];vertices[3]=first;
                }
                for(int i=0;i<steps;i++) {
                    mix(vertices[0],vertices[3],(float)i/steps,work[0]);mix(vertices[1],vertices[2],(float)i/steps,work[1]);
                    mix(vertices[1],vertices[2],(float)(i+1)/steps,work[2]);mix(vertices[0],vertices[3],(float)(i+1)/steps,work[3]);emit();
                }
            } else {
                for(int i=0;i<steps;i++)for(int j=0;j<steps-i;j++) {
                    triangle((float)i/steps,(float)j/steps,work[0]);triangle((float)(i+1)/steps,(float)j/steps,work[1]);
                    triangle((float)i/steps,(float)(j+1)/steps,work[2]);emit();
                    if(i+j<steps-1) {
                        triangle((float)(i+1)/steps,(float)j/steps,work[0]);triangle((float)(i+1)/steps,(float)(j+1)/steps,work[1]);
                        triangle((float)i/steps,(float)(j+1)/steps,work[2]);emit();
                    }
                }
            }
        }
        private void triangle(float u,float v,float[] dest) {
            for(int k=0;k<12;k++)dest[k]=vertices[0][k]*(1-u-v)+vertices[1][k]*u+vertices[2][k]*v;
        }
        private static void mix(float[] a,float[] b,float t,float[] dest) {
            for(int k=0;k<12;k++)dest[k]=a[k]+(b[k]-a[k])*t;
        }
        private void emit() {
            float[][] projected=viewport==null?null:new float[4][];boolean visible=false;
            for(int i=0;i<size;i++) {
                var v=work[i];
                if(bend)MeshDeformer.deform(v[0],v[1],v[2],bone,rig,positions[i]);
                else positions[i].set(v[0],v[1],v[2]);
            }
            if(bend) {
                normal.set(positions[1]).sub(positions[0]).cross(edge.set(positions[2]).sub(positions[0]));
                if(normal.lengthSquared()<1e-8f)normal.set(work[0][9],work[0][10],work[0][11]);
                normals.transform(normal).normalize();
            }
            for(int i=0;i<size;i++) {
                var v=work[i];var p=placement.transformPosition(positions[i]);
                if(!bend)normals.transform(normal.set(v[9],v[10],v[11])).normalize();
                int r=(int)v[3],g=(int)v[4],b=(int)v[5],a=(int)v[6];
                if((outline>>>24)!=0){r=outline>>16&255;g=outline>>8&255;b=outline&255;a=outline>>>24;}
                point[0]=p.x;point[1]=p.y;point[2]=p.z;point[3]=1;pose.transformPose(point);
                out.vertex(point[0],point[1],point[2]).color(r,g,b,a).uv(v[7],v[8]).overlayCoords(overlay).uv2(light)
                    .normal(pose,normal.x,normal.y,normal.z).endVertex();
                if(projected!=null) {
                    projected[i]=viewport.project(p.set(point[0],point[1],point[2]),v[7],v[8]);
                    visible|=a>=26;
                }
            }
            if(projected!=null&&visible) {
                if(size==3)projected[3]=projected[2];
                viewport.projectQuad(bone,projected,texture);
            }
        }
    }
    private PuppetWorkshop() {}
}
