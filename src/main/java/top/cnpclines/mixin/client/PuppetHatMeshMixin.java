package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelRenderer;
import noppes.npcs.client.model.Model2DRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.*;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Vector3f;

/** Projects the native 2D hat's display-list geometry on every preview frame. */
@Mixin(value=Model2DRenderer.class,remap=false)
public abstract class PuppetHatMeshMixin {
    @Shadow private float x1,x2,y1,y2,rotationOffsetX,rotationOffsetY,rotationOffsetZ,scaleX,scaleY,thickness;
    @Shadow private int width,height;
    @Group(name="puppetHatQuads",min=1,max=1)
    @Inject(method={"render(F)V","func_78785_a(F)V"},at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GlStateManager;func_179148_o(I)V"),require=0)
    private void cnpclines$mesh(float scale,CallbackInfo ci){
        if(PuppetClient.heldItemNode!=SkeletonDefinition.HAT)return;
        PuppetWorkbench viewport=PuppetClient.viewport;Matrix4f matrix=PuppetMesh.currentMatrix().translate(rotationOffsetX*scale,rotationOffsetY*scale,rotationOffsetZ*scale).scale(scaleX*width/height,scaleY,thickness).rotateX((float)Math.PI);
        if(((ModelRenderer)(Object)this).mirror)matrix.translate(0,0,-scale).rotateY((float)Math.PI);
        cnpclines$quad(viewport,matrix,new float[][]{{0,0,0,x1,y2},{1,0,0,x2,y2},{1,1,0,x2,y1},{0,1,0,x1,y1}});
        cnpclines$quad(viewport,matrix,new float[][]{{0,1,-scale,x1,y1},{1,1,-scale,x2,y1},{1,0,-scale,x2,y2},{0,0,-scale,x1,y2}});
        float halfU=.5f*(x1-x2)/width,halfV=.5f*(y2-y1)/height;
        for(int i=0;i<width;i++){
            float from=(float)i/width,to=(float)(i+1)/width,u=x1+(x2-x1)*from-halfU;
            cnpclines$quad(viewport,matrix,new float[][]{{from,0,-scale,u,y2},{from,0,0,u,y2},{from,1,0,u,y1},{from,1,-scale,u,y1}});
            cnpclines$quad(viewport,matrix,new float[][]{{to,1,-scale,u,y1},{to,1,0,u,y1},{to,0,0,u,y2},{to,0,-scale,u,y2}});
        }
        for(int i=0;i<height;i++){
            float from=(float)i/height,to=(float)(i+1)/height,v=y2+(y1-y2)*from-halfV;
            cnpclines$quad(viewport,matrix,new float[][]{{0,to,0,x1,v},{1,to,0,x2,v},{1,to,-scale,x2,v},{0,to,-scale,x1,v}});
            cnpclines$quad(viewport,matrix,new float[][]{{1,from,0,x2,v},{0,from,0,x1,v},{0,from,-scale,x1,v},{1,from,-scale,x2,v}});
        }
    }
    @Group(name="puppetHatQuads",min=1,max=1)
    @Inject(method={"render(F)V","func_78785_a(F)V"},at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/GlStateManager;callList(I)V"),require=0)
    private void cnpclines$meshDev(float scale,CallbackInfo ci){cnpclines$mesh(scale,ci);}
    private static void cnpclines$quad(PuppetWorkbench viewport,Matrix4f matrix,float[][] vertices){
        float[][] quad=new float[4][];for(int i=0;i<4;i++){float[] v=vertices[i];quad[i]=viewport.project(matrix.transformPosition(new Vector3f(v[0],v[1],v[2])),v[3],v[4]);}
        viewport.projectQuad(SkeletonDefinition.HAT,quad);
    }
}
