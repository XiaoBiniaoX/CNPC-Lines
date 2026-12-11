package top.cnpclines.puppet.client;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import org.lwjgl.opengl.GL11;
import top.cnpclines.puppet.MeshDeformer;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Vector3f;

/** Optional Armourer's Workshop bridge; Workshop types are confined to its pseudo mixins. */
public final class PuppetArmourers {
    private static final Matrix4f IDENTITY=new Matrix4f();
    private static final Deque<Skinning> SCOPES=new ArrayDeque<>();
    private static final class Skinning {
        final PuppetClient.Part part;final Matrix4f inverse;
        Skinning(PuppetClient.Part part){
            this.part=part;SkeletonDefinition bone=part.bone();
            boolean bent=bone.bendable&&(!part.rig().skin(bone).equals(IDENTITY,0.000001f)||part.rig().endSkin(bone)!=null&&!part.rig().endSkin(bone).equals(IDENTITY,0.000001f));
            inverse=bent?PuppetMesh.currentMatrix().invert():null;
        }
    }
    public static boolean begin(SkeletonDefinition bone,SkeletonDefinition attachment,float x,float y){
        ModelBiped model=PuppetClient.currentModel;if(model==null)return false;
        ModelRenderer source;
        switch(bone){
            case HEAD:source=model.bipedHead;break;
            case LEFT_ARM:source=model.bipedLeftArm;break;
            case RIGHT_ARM:source=model.bipedRightArm;break;
            case LEFT_LEG:source=model.bipedLeftLeg;break;
            case RIGHT_LEG:source=model.bipedRightLeg;break;
            default:source=model.bipedBody;break;
        }
        PuppetClient.Part part=PuppetClient.part(source);if(part==null)return false;
        GlStateManager.pushMatrix();
        PuppetClient.Part skin=new PuppetClient.Part(part.rig(),bone,part.slim(),false,source,attachment);
        PuppetMesh.transform(skin,bone,1/16f);
        SCOPES.push(new Skinning(skin));
        GlStateManager.translate(-x/16f,-y/16f,0);
        return true;
    }
    public static boolean bending(){return !SCOPES.isEmpty()&&SCOPES.peek().inverse!=null;}
    /** Called only for a dynamic pass, never while Workshop compiles a shared display list. */
    public static void deformBuffer(BufferBuilder buffer){
        Skinning skin=SCOPES.peek();Matrix4f toBone=new Matrix4f(skin.inverse).mul(PuppetMesh.currentMatrix()),fromBone=new Matrix4f(toBone).invert();
        ByteBuffer bytes=buffer.getByteBuffer();int stride=buffer.getVertexFormat().getSize(),normalOffset=buffer.getVertexFormat().getNormalOffset();
        Vector3f[] points={new Vector3f(),new Vector3f(),new Vector3f(),new Vector3f()};Vector3f normal=new Vector3f(),edge=new Vector3f();
        for(int base=0;base<buffer.getVertexCount();base+=4){
            for(int n=0;n<4;n++){
                int offset=(base+n)*stride;Vector3f p=points[n];toBone.transformPosition(p.set(bytes.getFloat(offset),bytes.getFloat(offset+4),bytes.getFloat(offset+8))).mul(16);
                MeshDeformer.deform(p.x,p.y,p.z,skin.part.bone(),skin.part.rig(),p);fromBone.transformPosition(p.mul(1/16f));
                bytes.putFloat(offset,p.x);bytes.putFloat(offset+4,p.y);bytes.putFloat(offset+8,p.z);
            }
            normal.set(points[1]).sub(points[0]).cross(edge.set(points[2]).sub(points[0]));if(normal.lengthSquared()>.00000001f)normal.normalize();else normal.set(0,1,0);
            for(int n=0;n<4;n++){int offset=(base+n)*stride+normalOffset;bytes.put(offset,(byte)(normal.x*127));bytes.put(offset+1,(byte)(normal.y*127));bytes.put(offset+2,(byte)(normal.z*127));}
        }
    }
    public static void renderPaint(ModelRenderer model,float scale){
        if(!model.showModel||model.isHidden)return;PuppetClient.Part part=SCOPES.peek().part;boolean normalized=GL11.glIsEnabled(GL11.GL_NORMALIZE);
        try{GL11.glEnable(GL11.GL_NORMALIZE);PuppetMesh.draw(new PuppetClient.Part(part.rig(),part.bone(),part.slim(),true,model,null),scale);}
        finally{if(!normalized)GL11.glDisable(GL11.GL_NORMALIZE);}
    }
    public static void end(){SCOPES.pop();GlStateManager.popMatrix();}
    private PuppetArmourers(){}
}
