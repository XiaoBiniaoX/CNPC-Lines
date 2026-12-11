package top.cnpclines.mixin.client;

import net.minecraft.client.model.ModelRenderer;
import noppes.npcs.client.layer.LayerHeadwear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import noppes.npcs.client.model.part.head.ModelHeadwear;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.client.*;

@Mixin(value=LayerHeadwear.class,remap=false)
public abstract class PuppetHeadwearMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$hidden(float swing,float amount,float age,float yaw,float pitch,float scale,CallbackInfo ci){
        if(PuppetClient.currentNpc==PuppetClient.preview&&PuppetClient.viewport!=null&&PuppetClient.viewport.hidden(SkeletonDefinition.HAT)){ci.cancel();return;}
        if(noppes.npcs.CustomNpcs.HeadWearType==1&&PuppetClient.currentModel!=null&&NpcSkinLayers.render(PuppetClient.currentModel.bipedHeadwear,scale,true))ci.cancel();
    }
    @Group(name="puppetHeadwear",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ModelRenderer;func_78794_c(F)V"),require=0)
    private void cnpclines$head(ModelRenderer head,float scale){PuppetClient.Part part=PuppetClient.part(head);if(part==null){head.postRender(scale);return;}PuppetMesh.transform(part,SkeletonDefinition.HAT,scale);if(PuppetClient.currentNpc==PuppetClient.preview&&PuppetClient.viewport!=null)PuppetClient.viewport.projectAttachmentControls(SkeletonDefinition.HAT,PuppetMesh.currentMatrix());}
    @Group(name="puppetHeadwear",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ModelRenderer;postRender(F)V"),require=0)
    private void cnpclines$headDev(ModelRenderer head,float scale){cnpclines$head(head,scale);}
    @Group(name="puppetHatMesh",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnoppes/npcs/client/model/part/head/ModelHeadwear;func_78785_a(F)V"),require=0)
    private void cnpclines$hat(ModelHeadwear model,float scale){
        SkeletonDefinition previous=PuppetClient.heldItemNode;
        PuppetClient.heldItemNode=PuppetClient.currentNpc==PuppetClient.preview&&PuppetClient.viewport!=null?SkeletonDefinition.HAT:null;
        try{model.render(scale);}finally{PuppetClient.heldItemNode=previous;}
    }
    @Group(name="puppetHatMesh",min=1,max=1)
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnoppes/npcs/client/model/part/head/ModelHeadwear;render(F)V"),require=0)
    private void cnpclines$hatDev(ModelHeadwear model,float scale){cnpclines$hat(model,scale);}
}
