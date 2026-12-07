package top.cnpclines.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.puppet.*;
import top.cnpclines.puppet.client.PuppetClient;

@Mixin(ItemInHandLayer.class)
public abstract class PuppetHeldItemMixin {
    @Redirect(method="renderArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void cnpclines$hand(ArmedModel model,HumanoidArm arm,PoseStack stack) {
        if(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc&&PuppetPackets.supported(npc)) {
            var rig=PuppetClient.rig(npc);
            if(rig!=null) {
                var node=arm==npc.getMainArm()?SkeletonDefinition.MAINHAND:SkeletonDefinition.OFFHAND;
                // Retain vanilla's grip transform relative to the wrist, including the slim-arm adjustment.
                float slimOffset=npc.getType()==noppes.npcs.CustomEntities.entityNpcAlex?(arm==HumanoidArm.LEFT?-.5f:.5f):0;
                var wrist=rig.matrix(node);
                stack.mulPoseMatrix(new Matrix4f().scaling(1/16f).mul(wrist).scale(16));
                stack.last().normal().mul(new Matrix3f(wrist).invert().transpose());
                if(npc==PuppetClient.preview&&PuppetClient.viewport!=null&&!PuppetClient.viewport.hidden(node))
                    PuppetClient.viewport.projectAttachmentControls(node,stack.last().pose());
                stack.translate(slimOffset/16f,-10/16f,0);
                return;
            }
        }
        model.translateToHand(arm,stack);
    }
    @Redirect(method="renderArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void cnpclines$item(ItemInHandRenderer renderer,LivingEntity entity,ItemStack item,ItemDisplayContext context,boolean left,PoseStack stack,MultiBufferSource buffers,int light) {
        var node=(left?HumanoidArm.LEFT:HumanoidArm.RIGHT)==entity.getMainArm()?SkeletonDefinition.MAINHAND:SkeletonDefinition.OFFHAND;
        var viewport=entity==PuppetClient.preview?PuppetClient.viewport:null;
        if(viewport!=null) {
            if(viewport.hidden(node))return;
            var original=buffers;
            buffers=type->{
                var out=original.getBuffer(type);
                if(type.mode()!=com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)return out;
                return viewport.projectBuffer(node,out);
            };
        }
        renderer.renderItem(entity,item,context,left,stack,buffers,light);
    }
}
