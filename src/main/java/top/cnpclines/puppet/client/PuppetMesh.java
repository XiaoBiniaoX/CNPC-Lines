package top.cnpclines.puppet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import top.cnpclines.puppet.MeshDeformer;

/** Cache each actual native Cube's local bind vertices, preserving UV, mirrors and skin inflation. */
public final class PuppetMesh {
    public record Vertex(float x,float y,float z,float u,float v) {}
    public record Quad(Vertex a,Vertex b,Vertex c,Vertex d) {}
    private static final Map<ModelPart,List<Quad>> MESHES=new WeakHashMap<>();

    private static List<Quad> build(PuppetClient.Part part) {
        return capture(buffer->part.model().visit(new PoseStack(),(matrix,path,index,cube)->{
            if(path.isEmpty())cube.compile(new PoseStack().last(),buffer,0,0,1,1,1,1);
        }),part.bone().bendable);
    }
    /** Capture generated skin meshes in local pixels, using the same subdivision and bending as the body. */
    public static List<Quad> capture(java.util.function.Consumer<VertexConsumer> render,boolean bendable) {
        Capture capture=new Capture();
        render.accept(capture);
        List<Quad> mesh=new ArrayList<>();
        for(int i=0;i<capture.vertices.size();i+=4) {
            Vertex a=capture.vertices.get(i),b=capture.vertices.get(i+1),c=capture.vertices.get(i+2),d=capture.vertices.get(i+3);
            if(bendable&&Math.abs(a.y-b.y)>Math.abs(a.y-d.y)) {Vertex old=a;a=b;b=c;c=d;d=old;}
            int strips=bendable?Math.max(1,Math.min(24,(int)Math.ceil(Math.abs(a.y-d.y)*2))):1;
            for(int n=0;n<strips;n++) {
                float from=(float)n/strips,to=(float)(n+1)/strips;
                mesh.add(new Quad(lerp(a,d,from),lerp(b,c,from),lerp(b,c,to),lerp(a,d,to)));
            }
        }
        return List.copyOf(mesh);
    }
    private static Vertex lerp(Vertex a,Vertex b,float t) {
        return new Vertex(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t,a.u+(b.u-a.u)*t,a.v+(b.v-a.v)*t);
    }
    public static void render(PuppetClient.Part part,PoseStack.Pose matrix,VertexConsumer buffer,int light,int overlay,float r,float g,float b,float alpha) {
        List<Quad> mesh=MESHES.computeIfAbsent(part.model(),ignored->build(part));
        render(part,mesh,matrix,buffer,light,overlay,r,g,b,alpha);
    }
    public static void render(PuppetClient.Part part,List<Quad> mesh,PoseStack.Pose matrix,VertexConsumer buffer,int light,int overlay,float r,float g,float b,float alpha) {
        Vector3f a=new Vector3f(),c=new Vector3f(),d=new Vector3f(),e=new Vector3f(),normal=new Vector3f(),edge=new Vector3f();
        for(Quad q:mesh) {
            deform(q.a,part,a);deform(q.b,part,c);deform(q.c,part,d);deform(q.d,part,e);
            normal.set(c).sub(a).cross(edge.set(d).sub(a));
            if(normal.lengthSquared()>.00000001f)normal.normalize();else normal.set(0,1,0);
            matrix.normal().transform(normal).normalize();
            matrix.pose().transformPosition(a.div(16));matrix.pose().transformPosition(c.div(16));
            matrix.pose().transformPosition(d.div(16));matrix.pose().transformPosition(e.div(16));
            buffer.vertex(a.x,a.y,a.z,r,g,b,alpha,q.a.u,q.a.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.vertex(c.x,c.y,c.z,r,g,b,alpha,q.b.u,q.b.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.vertex(d.x,d.y,d.z,r,g,b,alpha,q.c.u,q.c.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.vertex(e.x,e.y,e.z,r,g,b,alpha,q.d.u,q.d.v,overlay,light,normal.x,normal.y,normal.z);
            var viewport=PuppetClient.viewport;
            if(viewport!=null&&!part.sleeve())viewport.projectQuad(part.node(),new float[][]{viewport.project(a,q.a.u,q.a.v),viewport.project(c,q.b.u,q.b.v),viewport.project(d,q.c.u,q.c.v),viewport.project(e,q.d.u,q.d.v)});
        }
    }
    private static void deform(Vertex v,PuppetClient.Part part,Vector3f out) {
        MeshDeformer.deform(v.x,v.y,v.z,part.bone(),part.rig(),out);
    }
    private static final class Capture implements VertexConsumer {
        final List<Vertex> vertices=new ArrayList<>();
        float x,y,z,u,v;
        @Override public VertexConsumer vertex(double x,double y,double z){this.x=(float)x*16;this.y=(float)y*16;this.z=(float)z*16;return this;}
        @Override public VertexConsumer uv(float u,float v){this.u=u;this.v=v;return this;}
        @Override public void endVertex(){vertices.add(new Vertex(x,y,z,u,v));}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer overlayCoords(int u,int v){return this;}
        @Override public VertexConsumer uv2(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void defaultColor(int r,int g,int b,int a){}
        @Override public void unsetDefaultColor(){}
    }
    private PuppetMesh() {}
}
