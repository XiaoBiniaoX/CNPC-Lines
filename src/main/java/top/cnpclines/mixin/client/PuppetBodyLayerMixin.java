package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import noppes.npcs.client.layer.LayerBody;
import noppes.npcs.client.layer.LayerInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.*;
import top.cnpclines.puppet.client.*;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Quaternionf;
import top.cnpclines.puppet.math.org.joml.Vector3f;

/** Each native body attachment follows the skin at its own height, retaining its animation. */
@Mixin(value=LayerBody.class,remap=false)
public abstract class PuppetBodyLayerMixin extends LayerInterface {
    public PuppetBodyLayerMixin(RenderLiving render){super(render);}
    @Group(name="puppetBodyParent",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ModelRenderer;postRender(F)V"),require=0)
    private void cnpclines$parent(ModelRenderer body,float scale){PuppetClient.Part part=PuppetClient.part(body);if(part==null)body.postRender(scale);else PuppetMesh.transform(part,part.bone(),scale);}
    @Group(name="puppetBodyParent",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ModelRenderer;func_78794_c(F)V"),require=0)
    private void cnpclines$parentSrg(ModelRenderer body,float scale){cnpclines$parent(body,scale);}
    @Inject(method={"renderWings","renderBreasts","renderSkirt","renderFin"},at=@At("HEAD"),require=4)
    private void cnpclines$attachment(float scale,CallbackInfo ci){
        GlStateManager.pushMatrix();PuppetClient.Part part=PuppetClient.part(model.bipedBody);if(part==null)return;
        float y,z;
        switch(ci.getId()){
            case "renderWings":y=2.5f;z=1;break;
            case "renderBreasts":y=5;z=-3;break;
            case "renderSkirt":y=8.8f*1.04f;z=0;break;
            default:y=12;z=10;break;
        }
        SkeletonDefinition bone=part.bone();SkeletonPose rig=part.rig();PuppetAnimation.Pose pose=rig.get(bone);
        float weight=Math.max(0,Math.min(1,(y-12*pose.bendPosition())/(12*pose.distribution())+.5f));weight=1-weight*weight*(3-2*weight);
        Vector3f anchor=MeshDeformer.deform(0,y,z,bone,rig,new Vector3f());
        Quaternionf rotation=new Quaternionf().slerp(rig.skin(bone).getUnnormalizedRotation(new Quaternionf()).normalize(),weight);
        PuppetMesh.multiply(new Matrix4f().translation(anchor).rotate(rotation).translate(0,-y,-z),scale);
    }
    @Inject(method={"renderWings","renderBreasts","renderSkirt","renderFin"},at=@At("RETURN"),require=4)
    private void cnpclines$endAttachment(float scale,CallbackInfo ci){GlStateManager.popMatrix();}
}
