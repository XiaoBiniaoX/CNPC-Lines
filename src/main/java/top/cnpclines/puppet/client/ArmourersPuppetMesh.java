package top.cnpclines.puppet.client;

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
import moe.plushie.armourers_workshop.core.client.other.SkinRenderType;
import moe.plushie.armourers_workshop.core.client.render.element.SkinPartElement;
import moe.plushie.armourers_workshop.core.client.texture.SmartTexture;
import moe.plushie.armourers_workshop.core.data.DataContainer;
import moe.plushie.armourers_workshop.core.math.OpenPoseStack;
import moe.plushie.armourers_workshop.core.skin.texture.SkinPaintScheme;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import top.cnpclines.puppet.MeshDeformer;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.SkeletonPose;

/** Optional AW bridge. Static parts keep AW's VBO; only bent parts use its native face renderer. */
public final class ArmourersPuppetMesh {
    private static final Matrix4f IDENTITY=new Matrix4f();
    private static final DataContainer.Key<IRenderType> DIRECT_TYPE=DataContainer.key("cnpclines:puppet_mesh",
        (SkinRenderType type)->new DirectType(type));

    /** AW's static channel changes matrix state for the entire batch, including any raw vertices. */
    private static final class DirectType extends SkinRenderType {
        private final RenderType nativeType;
        private final boolean translucent;
        DirectType(SkinRenderType source) {
            RenderType original=source.get();
            nativeType=new RenderType("cnpclines_puppet_"+source.name(),original.format(),original.mode(),
                original.bufferSize(),original.affectsCrumbling(),original.sortOnUpload(),
                original::setupRenderState,original::clearRenderState) {
                @Override public boolean isOutline(){return original.isOutline();}
            };
            name="cnpclines_puppet_"+source.name();format=source.format();group=source.group();
            bufferSize=source.bufferSize();ordinal=source.ordinal();isOutline=source.isOutline();
            isEmissive=source.isEmissive();translucent=source.isTranslucent();outline=java.util.Optional.empty();
        }
        @Override public RenderType get(){return nativeType;}
        @Override public boolean isTranslucent(){return translucent;}
    }

    private static SkeletonDefinition bone(String joint) {
        return switch(joint) {
            case "Chest","Torso" -> SkeletonDefinition.TORSO;
            case "Arm_L","Hand_L" -> SkeletonDefinition.LEFT_ARM;
            case "Arm_R","Hand_R" -> SkeletonDefinition.RIGHT_ARM;
            case "Thigh_L","Leg_L","Foot_L" -> SkeletonDefinition.LEFT_LEG;
            case "Thigh_R","Leg_R","Foot_R" -> SkeletonDefinition.RIGHT_LEG;
            default -> null;
        };
    }
    private static boolean bent(SkeletonPose rig,SkeletonDefinition bone) {
        return bone!=null&&(!rig.skin(bone).equals(IDENTITY)||
            (rig.endSkin(bone)!=null&&!rig.endSkin(bone).equals(IDENTITY)));
    }

    /** -1 leaves the complete original AW render path untouched. */
    public static int render(BakedSkin skin,SkinPaintScheme scheme,BakedArmature armature,
                             ConcurrentRenderingContext context,SkeletonPose rig) {
        boolean needsDeformation=false;
        for(var part:skin.parts()) {
            var joint=armature.jointByPart(part);
            if(joint!=null&&bent(rig,bone(joint.name()))) {needsDeformation=true;break;}
        }
        var viewport=rig==PuppetClient.previewSkeleton?PuppetClient.viewport:null;
        if(!needsDeformation&&viewport==null)return -1;
        var stack=context.ctm();int count=0;
        for(var part:skin.parts()) {
            if(part.isVisible())count++;
            var joint=armature.jointByPart(part);
            var transform=armature.transformByPart(part);
            if(transform==null)continue;
            stack.pushPose();
            transform.apply(stack);
            var bone=joint==null?null:bone(joint.name());
            var pickBone=bone!=null?bone:joint==null?null:switch(joint.name()) {
                case "Head","Hat" -> SkeletonDefinition.HEAD;
                case "Skirt","Backpack","Wing_L","Wing_R","Phalanx_L","Phalanx_R" -> SkeletonDefinition.TORSO;
                default -> null;
            };
            if(!bent(rig,bone))bone=null;
            var local=new OpenPoseStack();
            if(bone!=null) {
                float offset=switch(joint.name()) {case "Torso","Leg_L","Leg_R" -> 6;case "Hand_L","Hand_R" -> 4;default -> 0;};
                // Undo AW's lower-half origin in the draw matrix, restore it before vertex skinning.
                stack.translate(0,-offset,0);local.translate(0,offset,0);
            }
            drawPart(part,skin,scheme,context,rig,bone,local,needsDeformation,viewport,pickBone);
            stack.popPose();
        }
        return needsDeformation?count:-1;
    }

    private static void drawPart(BakedSkinPart part,BakedSkin skin,SkinPaintScheme scheme,
                                  ConcurrentRenderingContext context,SkeletonPose rig,SkeletonDefinition bone,
                                  OpenPoseStack local,boolean draw,PuppetWorkbench viewport,SkeletonDefinition pickBone) {
        IPoseStack stack=bone==null?context.ctm():local;
        stack.pushPose();part.transform().apply(stack);
        if(part.isVisible()&&draw) {
            if(bone==null)context.draw(SkinPartElement.newInstance(part,skin,scheme,context));
            else {
                var bindPose=local.last().copy();
                var deformBone=bone;
                part.quads().forEach((type,faces)->{
                    context.draw(new Element(type,faces,part,scheme,rig,deformBone,bindPose,context.lightmap(),context.overlay(),0));
                    if((context.outlineColor()&0xff000000)!=0)type.outline().ifPresent(outline->
                        context.draw(new Element(outline,faces,part,scheme,rig,deformBone,bindPose,context.lightmap(),context.overlay(),context.outlineColor())));
                });
            }
        }
        if(part.isVisible()&&viewport!=null&&pickBone!=null&&!viewport.hidden(pickBone)) {
            var bindPose=bone==null?new OpenPoseStack().last():local.last().copy();
            part.quads().forEach((type,faces)->new Element(type,faces,part,scheme,rig,bone,bindPose,context.lightmap(),context.overlay(),0)
                .render(context.ctm().last(),new PickingConsumer(viewport,pickBone,type.format().mode())));
        }
        for(var child:part.children())drawPart(child,skin,scheme,context,rig,bone,local,draw,viewport,pickBone);
        stack.popPose();
    }

    /** All pose data is captured now: AW may consume these elements after the current NPC changes. */
    private record Element(IRenderType sourceType,BakedGeometryQuads.CompressedList<BakedGeometryFace> faces,
                           BakedSkinPart part,SkinPaintScheme scheme,SkeletonPose rig,SkeletonDefinition bone,
                           OpenPoseStack.Pose bindPose,int light,int overlay,int outline)
            implements IGraphicsElement,IGraphicsRenderable {
        @Override public IRenderType renderType(){return DataContainer.of(sourceType,DIRECT_TYPE);}
        @Override public void render(IPoseStack.Pose pose,IVertexConsumer builder) {
            var texture=SmartTexture.of(sourceType);if(texture!=null)texture.retain();
            try {
                var local=new OpenPoseStack();
                var capture=new DeformingConsumer(builder,pose,rig,bone,faces.renderType().format().mode(),sourceType.format().mode(),outline);
                faces.forEach((transform,list)->{
                    local.last().set(bindPose);transform.apply(local);
                    for(var face:list)face.render(part,scheme,light,overlay,local,capture);
                });
            } finally {if(texture!=null)texture.release();}
        }
    }

    /** Capture AW's resolved colors/UVs in whole-limb pixels, subdivide, then use the skin's deformer. */
    private static final class DeformingConsumer implements IVertexConsumer {
        private final IVertexConsumer target;
        private final IPoseStack.Pose pose;
        private final SkeletonPose rig;
        private final SkeletonDefinition bone;
        private final int primitive,outline;
        private final boolean quadOutput;
        private final float[][] vertices=new float[4][5],first=new float[8][5],second=new float[8][5];
        private final Vector3f[] deformed={new Vector3f(),new Vector3f(),new Vector3f(),new Vector3f()};
        private final Vector3f edge=new Vector3f(),normal=new Vector3f();
        private final float[] position=new float[4],direction=new float[3];
        private int index,r,g,b,a,overlay,light;

        DeformingConsumer(IVertexConsumer target,IPoseStack.Pose pose,SkeletonPose rig,SkeletonDefinition bone,
                          IVertexFormat.Mode inputMode,IVertexFormat.Mode outputMode,int outline) {
            this.target=target;this.pose=pose;this.rig=rig;this.bone=bone;this.outline=outline;
            primitive=inputMode==IVertexFormat.Mode.TRIANGLES?3:4;
            quadOutput=outputMode!=IVertexFormat.Mode.TRIANGLES;
        }
        @Override public IVertexConsumer vertex(float x,float y,float z) {
            vertices[index][0]=x;vertices[index][1]=y;vertices[index][2]=z;return this;
        }
        @Override public IVertexConsumer uv(float u,float v) {vertices[index][3]=u;vertices[index][4]=v;return this;}
        @Override public IVertexConsumer color(int r,int g,int b,int a) {this.r=r;this.g=g;this.b=b;this.a=a;return this;}
        @Override public IVertexConsumer overlayCoords(int u,int v) {overlay=(v<<16)|(u&0xffff);return this;}
        @Override public IVertexConsumer uv2(int u,int v) {light=(v<<16)|(u&0xffff);return this;}
        @Override public IVertexConsumer normal(float x,float y,float z) {return this;}
        @Override public void endVertex() {if(++index==primitive){draw();index=0;}}

        private void draw() {
            float min=vertices[0][1],max=min;
            for(int i=1;i<primitive;i++){min=Math.min(min,vertices[i][1]);max=Math.max(max,vertices[i][1]);}
            int strips=bone==null?1:Math.max(1,Math.min(24,(int)Math.ceil((max-min)*2)));
            if(strips==1) {
                emit(vertices[0],vertices[1],vertices[2],primitive==4&&quadOutput?vertices[3]:null);
                if(primitive==4&&!quadOutput)emit(vertices[0],vertices[2],vertices[3],null);
                return;
            }
            for(int strip=0;strip<strips;strip++) {
                int n=clip(vertices,primitive,first,min+(max-min)*strip/strips,true);
                n=clip(first,n,second,min+(max-min)*(strip+1)/strips,false);
                if(n==4&&quadOutput)emit(second[0],second[1],second[2],second[3]);
                else for(int i=1;i+1<n;i++)emit(second[0],second[i],second[i+1],null);
            }
        }
        private static int clip(float[][] in,int count,float[][] out,float y,boolean above) {
            int n=0;
            for(int i=0;i<count;i++) {
                float[] a=in[(i+count-1)%count],b=in[i];
                boolean ai=above?a[1]>=y:a[1]<=y,bi=above?b[1]>=y:b[1]<=y;
                if(ai!=bi) {
                    float t=(y-a[1])/(b[1]-a[1]);
                    if(t>0&&t<1) {for(int c=0;c<5;c++)out[n][c]=a[c]+(b[c]-a[c])*t;n++;}
                }
                if(bi) {System.arraycopy(b,0,out[n],0,5);n++;}
            }
            return n;
        }
        private void emit(float[] a,float[] b,float[] c,float[] d) {
            deform(a,deformed[0]);deform(b,deformed[1]);deform(c,deformed[2]);
            normal.set(deformed[1]).sub(deformed[0]).cross(edge.set(deformed[2]).sub(deformed[0]));
            if(normal.lengthSquared()<1e-12f)return;
            normal.normalize();direction[0]=normal.x;direction[1]=normal.y;direction[2]=normal.z;
            pose.transformNormal(direction);
            normal.set(direction[0],direction[1],direction[2]).normalize();
            write(a,deformed[0]);write(b,deformed[1]);write(c,deformed[2]);
            if(d!=null) {deform(d,deformed[3]);write(d,deformed[3]);}
            else if(quadOutput)write(c,deformed[2]);
        }
        private void deform(float[] vertex,Vector3f out) {
            if(bone==null)out.set(vertex[0],vertex[1],vertex[2]);
            else MeshDeformer.deform(vertex[0],vertex[1],vertex[2],bone,rig,out);
        }
        private void write(float[] vertex,Vector3f v) {
            position[0]=v.x;position[1]=v.y;position[2]=v.z;position[3]=1;pose.transformPose(position);
            target.vertex(position[0],position[1],position[2]);
            if(outline!=0)target.color(outline);else target.color(r,g,b,a);
            target.uv(vertex[3],vertex[4]);target.overlayCoords(overlay);target.uv2(light);
            target.normal(normal.x,normal.y,normal.z);target.endVertex();
        }
    }
    /** Receives resolved world/preview vertices without sending clothing to the selection-line buffer. */
    private static final class PickingConsumer implements IVertexConsumer {
        private final PuppetWorkbench viewport;
        private final SkeletonDefinition bone;
        private final float[][] face;
        private int index,alpha;
        PickingConsumer(PuppetWorkbench viewport,SkeletonDefinition bone,IVertexFormat.Mode mode) {
            this.viewport=viewport;this.bone=bone;face=new float[mode==IVertexFormat.Mode.TRIANGLES?3:4][];
        }
        @Override public IVertexConsumer vertex(float x,float y,float z) {face[index]=viewport.project(new Vector3f(x,y,z));return this;}
        @Override public IVertexConsumer color(int r,int g,int b,int a) {alpha=a;return this;}
        @Override public IVertexConsumer uv(float u,float v) {return this;}
        @Override public IVertexConsumer overlayCoords(int u,int v) {return this;}
        @Override public IVertexConsumer uv2(int u,int v) {return this;}
        @Override public IVertexConsumer normal(float x,float y,float z) {return this;}
        @Override public void endVertex() {
            if(++index==face.length) {if(alpha>=26)viewport.projectClothingPickFace(bone,face.clone());index=0;}
        }
    }
    private ArmourersPuppetMesh() {}
}
