package top.cnpclines.puppet.client;

import java.nio.FloatBuffer;
import java.util.*;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import top.cnpclines.mixin.client.PuppetModelBoxAccess;
import top.cnpclines.puppet.*;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Vector3f;

/** Real ModelBox UVs, inflation and mirroring, subdivided before skinning. */
public final class PuppetMesh {
    private static final Map<ModelRenderer,List<Quad>> MESHES=new WeakHashMap<>();
    private static final FloatBuffer MATRIX=BufferUtils.createFloatBuffer(16);
    static final class Vertex {
        final float x,y,z,u,v;
        Vertex(float x,float y,float z,float u,float v){this.x=x;this.y=y;this.z=z;this.u=u;this.v=v;}
        Vertex(PositionTextureVertex p){this((float)p.vector3D.x,(float)p.vector3D.y,(float)p.vector3D.z,p.texturePositionX,p.texturePositionY);}
    }
    static final class Quad {
        final Vertex a,b,c,d;
        Quad(Vertex a,Vertex b,Vertex c,Vertex d){this.a=a;this.b=b;this.c=c;this.d=d;}
    }
    private static List<Quad> build(PuppetClient.Part part){
        List<Quad> mesh=new ArrayList<>();for(ModelBox box:part.model().cubeList)for(TexturedQuad quad:((PuppetModelBoxAccess)box).cnpclines$quads()){
            PositionTextureVertex[] vertices=quad.vertexPositions;Vertex a=new Vertex(vertices[0]),b=new Vertex(vertices[1]),c=new Vertex(vertices[2]),d=new Vertex(vertices[3]);
            if(part.bone().bendable&&Math.abs(a.y-b.y)>Math.abs(a.y-d.y)){Vertex old=a;a=b;b=c;c=d;d=old;}
            int strips=part.bone().bendable&&Math.abs(a.y-d.y)>.001f?24:1;for(int n=0;n<strips;n++){float from=(float)n/strips,to=(float)(n+1)/strips;mesh.add(new Quad(lerp(a,d,from),lerp(b,c,from),lerp(b,c,to),lerp(a,d,to)));}
        }return mesh;
    }
    private static Vertex lerp(Vertex a,Vertex b,float t){return new Vertex(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t,a.u+(b.u-a.u)*t,a.v+(b.v-a.v)*t);}
    public static Matrix4f currentMatrix(){MATRIX.clear();GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX,MATRIX);return new Matrix4f().set(MATRIX);}
    public static Matrix4f projection(){MATRIX.clear();GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX,MATRIX);return new Matrix4f().set(MATRIX);}
    public static void multiply(Matrix4f matrix,float scale){MATRIX.clear();new Matrix4f().scaling(scale).mul(matrix).scale(1/scale).get(MATRIX);GlStateManager.multMatrix(MATRIX);}
    public static boolean render(ModelRenderer model,float scale){
        PuppetClient.Part part=PuppetClient.part(model);if(part==null)return false;
        if(!model.showModel||model.isHidden)return true;PuppetWorkbench viewport=PuppetClient.viewport;
        if(viewport!=null){viewport.projectSkeleton(currentMatrix(),part.rig());if(viewport.hidden(part.bone())||viewport.hidden(part.node()))return true;}
        GlStateManager.pushMatrix();boolean normalized=GL11.glIsEnabled(GL11.GL_NORMALIZE);
        try{
            transform(part,part.bone(),scale);
            if(viewport!=null&&part.attachment()!=null&&(part.attachment()!=SkeletonDefinition.CHESTPLATE||part.bone()==SkeletonDefinition.TORSO))viewport.projectAttachmentControls(part.attachment(),currentMatrix());
            GL11.glEnable(GL11.GL_NORMALIZE);draw(part,scale);
            if(model.childModels!=null){if(part.bone().bendable)multiply(part.bone()==SkeletonDefinition.TORSO?part.rig().skin(part.bone()):part.rig().endSkin(part.bone()),scale);for(ModelRenderer child:model.childModels)child.render(scale);}
        }finally{if(!normalized)GL11.glDisable(GL11.GL_NORMALIZE);GlStateManager.popMatrix();}
        return true;
    }
    /** Native proportions are shared by the mesh, second skin and independent NPC layers. */
    public static void transform(PuppetClient.Part part,SkeletonDefinition bone,float scale){
        noppes.npcs.ModelPartConfig config=part.model() instanceof noppes.npcs.client.model.ModelScaleRenderer?((noppes.npcs.client.model.ModelScaleRenderer)part.model()).config:null;
        if(config!=null)GlStateManager.translate(config.transX,config.transY,config.transZ);
        multiply(part.rig().matrix(bone),scale);
        if(part.attachment()!=null){Matrix4f attachment=new Matrix4f();SkeletonPose.local(attachment,0,0,0,part.rig().get(part.attachment()));multiply(attachment,scale);}
        if(config!=null)GlStateManager.scale(config.scaleX,config.scaleY,config.scaleZ);
    }
    public static boolean postRender(ModelRenderer model,float scale){PuppetClient.Part part=PuppetClient.part(model);if(part==null)return false;transform(part,part.bone(),scale);if(part.bone().bendable)multiply(part.bone()==SkeletonDefinition.TORSO?part.rig().skin(part.bone()):part.rig().endSkin(part.bone()),scale);return true;}
    public static void draw(PuppetClient.Part part,float scale){
        draw(part,scale,MESHES.computeIfAbsent(part.model(),ignored->build(part)));
    }
    static void draw(PuppetClient.Part part,float scale,List<Quad> mesh){
        Vector3f a=new Vector3f(),b=new Vector3f(),c=new Vector3f(),d=new Vector3f(),normal=new Vector3f(),edge=new Vector3f();
        PuppetWorkbench viewport=part==null?null:PuppetClient.viewport;Matrix4f matrix=viewport==null?null:currentMatrix();BufferBuilder buffer=Tessellator.getInstance().getBuffer();buffer.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_TEX_NORMAL);
        for(Quad q:mesh){
            if(part==null){a.set(q.a.x,q.a.y,q.a.z);b.set(q.b.x,q.b.y,q.b.z);c.set(q.c.x,q.c.y,q.c.z);d.set(q.d.x,q.d.y,q.d.z);}
            else{MeshDeformer.deform(q.a.x,q.a.y,q.a.z,part.bone(),part.rig(),a);MeshDeformer.deform(q.b.x,q.b.y,q.b.z,part.bone(),part.rig(),b);MeshDeformer.deform(q.c.x,q.c.y,q.c.z,part.bone(),part.rig(),c);MeshDeformer.deform(q.d.x,q.d.y,q.d.z,part.bone(),part.rig(),d);}
            normal.set(b).sub(a).cross(edge.set(c).sub(a));if(normal.lengthSquared()>.00000001f)normal.normalize();else normal.set(0,1,0);
            buffer.pos(a.x*scale,a.y*scale,a.z*scale).tex(q.a.u,q.a.v).normal(normal.x,normal.y,normal.z).endVertex();buffer.pos(b.x*scale,b.y*scale,b.z*scale).tex(q.b.u,q.b.v).normal(normal.x,normal.y,normal.z).endVertex();buffer.pos(c.x*scale,c.y*scale,c.z*scale).tex(q.c.u,q.c.v).normal(normal.x,normal.y,normal.z).endVertex();buffer.pos(d.x*scale,d.y*scale,d.z*scale).tex(q.d.u,q.d.v).normal(normal.x,normal.y,normal.z).endVertex();
            if(viewport!=null&&!part.sleeve())viewport.projectQuad(part.node(),new float[][]{viewport.project(matrix.transformPosition(a.mul(scale)),q.a.u,q.a.v),viewport.project(matrix.transformPosition(b.mul(scale)),q.b.u,q.b.v),viewport.project(matrix.transformPosition(c.mul(scale)),q.c.u,q.c.v),viewport.project(matrix.transformPosition(d.mul(scale)),q.d.u,q.d.v)});
        }Tessellator.getInstance().draw();
    }
    private PuppetMesh(){}
}
