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
    record Vertex(float x,float y,float z,float u,float v) {}
    record Quad(Vertex a,Vertex b,Vertex c,Vertex d) {}
    private static final Map<ModelPart,List<Quad>> MESHES=new WeakHashMap<>();

    private static List<Quad> build(PuppetClient.Part part) {
        return capture(out->part.model().visit(new PoseStack(),(matrix,path,index,cube)->{
            if(path.isEmpty())cube.compile(new PoseStack().last(),out,0,0,-1);
        }),part.bone().bendable);
    }
    /** Capture native cubes or an optional skin-layer mesh in the same local pixel space. */
    static List<Quad> capture(java.util.function.Consumer<VertexConsumer> render,boolean bendable) {
        Capture capture=new Capture();
        render.accept(capture);
        List<Quad> mesh=new ArrayList<>();
        for(int i=0;i<capture.vertices.size();i+=4) {
            Vertex a=capture.vertices.get(i),b=capture.vertices.get(i+1),c=capture.vertices.get(i+2),d=capture.vertices.get(i+3);
            if(bendable&&Math.abs(a.y-b.y)>Math.abs(a.y-d.y)) {Vertex old=a;a=b;b=c;c=d;d=old;}
            int strips=bendable?Math.max(1,(int)Math.ceil(Math.abs(a.y-d.y)*2)):1;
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
    public static void render(PuppetClient.Part part,PoseStack.Pose matrix,VertexConsumer buffer,int light,int overlay,int color) {
        List<Quad> mesh=MESHES.computeIfAbsent(part.model(),ignored->build(part));
        render(mesh,part,matrix,buffer,light,overlay,color);
    }
    static void render(List<Quad> mesh,PuppetClient.Part part,PoseStack.Pose matrix,VertexConsumer buffer,int light,int overlay,int color) {
        Vector3f a=new Vector3f(),c=new Vector3f(),d=new Vector3f(),e=new Vector3f(),normal=new Vector3f(),edge=new Vector3f();
        for(Quad q:mesh) {
            deform(q.a,part,a);deform(q.b,part,c);deform(q.c,part,d);deform(q.d,part,e);
            normal.set(c).sub(a).cross(edge.set(d).sub(a));
            if(normal.lengthSquared()>.00000001f)normal.normalize();else normal.set(0,1,0);
            matrix.normal().transform(normal).normalize();
            matrix.pose().transformPosition(a.div(16));matrix.pose().transformPosition(c.div(16));
            matrix.pose().transformPosition(d.div(16));matrix.pose().transformPosition(e.div(16));
            buffer.addVertex(a.x,a.y,a.z,color,q.a.u,q.a.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.addVertex(c.x,c.y,c.z,color,q.b.u,q.b.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.addVertex(d.x,d.y,d.z,color,q.c.u,q.c.v,overlay,light,normal.x,normal.y,normal.z);
            buffer.addVertex(e.x,e.y,e.z,color,q.d.u,q.d.v,overlay,light,normal.x,normal.y,normal.z);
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
        @Override public VertexConsumer addVertex(float x,float y,float z){this.x=x*16;this.y=y*16;this.z=z*16;return this;}
        @Override public VertexConsumer setUv(float u,float v){vertices.add(new Vertex(x,y,z,u,v));return this;}
        @Override public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer setUv1(int u,int v){return this;}
        @Override public VertexConsumer setUv2(int u,int v){return this;}
        @Override public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
    private PuppetMesh() {}
}
