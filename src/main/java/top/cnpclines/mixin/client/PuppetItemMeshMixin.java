package top.cnpclines.mixin.client;

import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.*;
import top.cnpclines.puppet.math.org.joml.Matrix4f;
import top.cnpclines.puppet.math.org.joml.Vector3f;

/** Collects the actual baked item geometry after its native grip/model transforms. */
@Mixin(RenderItem.class)
public abstract class PuppetItemMeshMixin {
    @Inject(method="renderQuads",at=@At("HEAD"),require=1)
    private void cnpclines$quads(BufferBuilder buffer,List<BakedQuad> quads,int color,ItemStack item,CallbackInfo ci){
        if(PuppetClient.heldItemNode==null||item.isEmpty()||quads.isEmpty())return;
        PuppetWorkbench viewport=PuppetClient.viewport;Matrix4f matrix=PuppetMesh.currentMatrix();
        for(BakedQuad quad:quads){
            int[] data=quad.getVertexData();int stride=data.length/4,uv=quad.getFormat().getUvOffsetById(0)/4;TextureAtlasSprite sprite=quad.getSprite();float[][] projected=new float[4][];
            for(int i=0;i<4;i++){int start=i*stride;Vector3f vertex=new Vector3f(Float.intBitsToFloat(data[start]),Float.intBitsToFloat(data[start+1]),Float.intBitsToFloat(data[start+2]));
                projected[i]=viewport.project(matrix.transformPosition(vertex),sprite.getUnInterpolatedU(Float.intBitsToFloat(data[start+uv]))/16,sprite.getUnInterpolatedV(Float.intBitsToFloat(data[start+uv+1]))/16);
            }
            ResourceLocation icon=new ResourceLocation(sprite.getIconName());viewport.projectQuad(PuppetClient.heldItemNode,projected,new ResourceLocation(icon.getNamespace(),"textures/"+icon.getPath()+".png"));
        }
    }
}
