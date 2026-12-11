package top.cnpclines.mixin.client;

import java.util.ArrayList;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moe.plushie.armourers_workshop.client.model.SkinModel;
import moe.plushie.armourers_workshop.client.model.bake.ColouredFace;
import moe.plushie.armourers_workshop.client.render.DisplayList;
import moe.plushie.armourers_workshop.client.render.IRenderBuffer;
import moe.plushie.armourers_workshop.client.render.SkinPartRenderData;
import moe.plushie.armourers_workshop.client.skin.ClientSkinPartData;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import top.cnpclines.puppet.client.PuppetArmourers;

/** Replay the selected dyed pass without putting the NPC pose into a shared display list. */
@Pseudo
@Mixin(targets="moe.plushie.armourers_workshop.client.render.SkinPartRenderer",remap=false)
public abstract class PuppetArmourersMeshMixin {
    @Unique private boolean cnpclines$dynamic;
    @Shadow private void renderVertexList(ArrayList<ColouredFace> faces,SkinPartRenderData data,ClientSkinPartData part){}

    @WrapOperation(method="renderPart",at=@At(value="INVOKE",target="Lmoe/plushie/armourers_workshop/client/render/DisplayList;render()V"),require=1,remap=false)
    private void cnpclines$drawPose(DisplayList list,Operation<Void> original,SkinPartRenderData data){
        if(!PuppetArmourers.bending()){original.call(list);return;}
        ClientSkinPartData part=data.getSkinPart().getClientSkinPartData();SkinModel model=part.getModelForDye(data);
        for(int n=0;n<model.displayList.length;n++)if(model.displayList[n]==list){
            boolean previous=cnpclines$dynamic,normalized=GL11.glIsEnabled(GL11.GL_NORMALIZE);cnpclines$dynamic=true;
            try{GL11.glEnable(GL11.GL_NORMALIZE);renderVertexList(part.vertexLists[n],data,part);}
            finally{cnpclines$dynamic=previous;if(!normalized)GL11.glDisable(GL11.GL_NORMALIZE);}
            return;
        }
    }
    @WrapOperation(method="renderVertexList",at=@At(value="INVOKE",target="Lmoe/plushie/armourers_workshop/client/render/IRenderBuffer;draw()V"),require=1,remap=false)
    private void cnpclines$vertices(IRenderBuffer buffer,Operation<Void> original){
        if(cnpclines$dynamic)PuppetArmourers.deformBuffer(Tessellator.getInstance().getBuffer());
        original.call(buffer);
    }
}
