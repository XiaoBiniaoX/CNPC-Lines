package top.cnpclines.puppet.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.*;
import top.cnpclines.puppet.*;

/** Client scopes. Preview never changes entity persistence or dispatches scripts. */
public final class PuppetClient {
    public static EntityCustomNpc preview,currentNpc;
    public static SkeletonPose previewSkeleton;
    public static ModelBiped currentModel,armorModel;
    public static EntityEquipmentSlot armorSlot;
    public static net.minecraft.util.ResourceLocation armorTexture;
    public static SkeletonDefinition heldItemNode;
    public static PuppetWorkbench viewport;
    private static final Deque<Scope> SCOPES=new ArrayDeque<>();
    private static final Map<EntityCustomNpc,Evaluation> EVALUATED=new WeakHashMap<>();
    private static final class Scope {
        final EntityCustomNpc npc;final ModelBiped model,armor;final EntityEquipmentSlot slot;final net.minecraft.util.ResourceLocation texture;final SkeletonDefinition item;
        Scope(){npc=currentNpc;model=currentModel;armor=armorModel;slot=armorSlot;texture=armorTexture;item=heldItemNode;}
    }
    private static final class Evaluation {
        final PuppetState state;final PuppetAnimation.Clip clip;final double time,base,partial;final long tick;final boolean stopped;final SkeletonPose rig;
        Evaluation(PuppetState state,double partial,long tick,boolean slim,boolean left){this.state=state;this.clip=state.clip;this.stopped=state.player.stopped;this.time=state.player.time;this.base=state.behaviors.base.time;this.partial=partial;this.tick=tick;rig=new SkeletonPose(bone->state.behaviors.pose(state,bone,partial,tick),slim,left);}
    }
    public static final class Part {
        private final SkeletonPose rig;private final SkeletonDefinition bone,attachment;private final boolean slim,sleeve;private final ModelRenderer model;
        Part(SkeletonPose rig,SkeletonDefinition bone,boolean slim,boolean sleeve,ModelRenderer model,SkeletonDefinition attachment){this.rig=rig;this.bone=bone;this.slim=slim;this.sleeve=sleeve;this.model=model;this.attachment=attachment;}
        public SkeletonPose rig(){return rig;} public SkeletonDefinition bone(){return bone;} public boolean slim(){return slim;} public boolean sleeve(){return sleeve;} public ModelRenderer model(){return model;}
        public SkeletonDefinition attachment(){return attachment;} public SkeletonDefinition node(){return attachment==null?bone:attachment;} public PuppetAnimation.Pose pose(){return rig.get(bone);}
    }
    public static void begin(EntityCustomNpc npc,ModelBiped model){SCOPES.push(new Scope());currentNpc=npc;currentModel=model;armorModel=null;armorSlot=null;armorTexture=null;heldItemNode=null;}
    public static void end(){Scope previous=SCOPES.pop();currentNpc=previous.npc;currentModel=previous.model;armorModel=previous.armor;armorSlot=previous.slot;armorTexture=previous.texture;heldItemNode=previous.item;}
    // Early vanilla mixins use vanilla-only signatures; NPC types are resolved when rendering actually runs.
    public static boolean beginRender(Render<Entity> renderer,Entity entity){
        if(!(renderer instanceof RenderCustomNpc)||!(entity instanceof EntityCustomNpc))return false;
        begin((EntityCustomNpc)entity,((RenderCustomNpc)renderer).npcmodel);return true;
    }
    public static boolean translateHand(EnumHandSide arm){
        if(currentNpc==null||!PuppetPackets.supported(currentNpc))return false;SkeletonPose rig=rig(currentNpc);if(rig==null)return false;
        SkeletonDefinition node=arm==currentNpc.getPrimaryHand()?SkeletonDefinition.MAINHAND:SkeletonDefinition.OFFHAND;
        PuppetMesh.multiply(rig.matrix(node),1/16f);
        if(currentNpc==preview&&viewport!=null&&!viewport.hidden(node))viewport.projectAttachmentControls(node,PuppetMesh.currentMatrix());
        float slimOffset=currentNpc instanceof EntityNpcAlex?(arm==EnumHandSide.LEFT?-.5f:.5f):0;GlStateManager.translate(slimOffset/16f,-10/16f,0);return true;
    }
    public static void renderHeldItem(ItemRenderer renderer,EntityLivingBase entity,ItemStack item,ItemCameraTransforms.TransformType type,boolean left){
        SkeletonDefinition node=(left?EnumHandSide.LEFT:EnumHandSide.RIGHT)==entity.getPrimaryHand()?SkeletonDefinition.MAINHAND:SkeletonDefinition.OFFHAND;
        PuppetWorkbench view=entity==preview?viewport:null;
        if(view!=null&&view.hidden(node))return;
        SkeletonDefinition previous=heldItemNode;heldItemNode=view==null?null:node;
        try{renderer.renderItemSide(entity,item,type,left);}finally{heldItemNode=previous;}
    }
    public static Part part(ModelRenderer part){
        EntityCustomNpc npc=currentNpc;if(npc==null||!PuppetPackets.supported(npc))return null;ModelBiped model=armorModel==null?currentModel:armorModel;if(model==null)return null;
        SkeletonDefinition bone,attachment=null;boolean sleeve=false;ModelPlayer player=model instanceof ModelPlayer?(ModelPlayer)model:null;
        if(part==model.bipedHead){bone=SkeletonDefinition.HEAD;if(armorModel!=null)attachment=SkeletonDefinition.HELMET;}
        else if(part==model.bipedHeadwear){bone=armorModel==null?SkeletonDefinition.HAT:SkeletonDefinition.HEAD;if(armorModel!=null)attachment=SkeletonDefinition.HELMET;}
        else if(part==model.bipedBody||player!=null&&part==player.bipedBodyWear){bone=SkeletonDefinition.TORSO;sleeve=part!=model.bipedBody;if(armorModel!=null)attachment=armorSlot==EntityEquipmentSlot.LEGS?SkeletonDefinition.LEGGINGS_WAIST:SkeletonDefinition.CHESTPLATE;}
        else if(part==model.bipedRightArm||player!=null&&part==player.bipedRightArmwear){bone=SkeletonDefinition.RIGHT_ARM;sleeve=part!=model.bipedRightArm;if(armorModel!=null)attachment=SkeletonDefinition.CHESTPLATE;}
        else if(part==model.bipedLeftArm||player!=null&&part==player.bipedLeftArmwear){bone=SkeletonDefinition.LEFT_ARM;sleeve=part!=model.bipedLeftArm;if(armorModel!=null)attachment=SkeletonDefinition.CHESTPLATE;}
        else if(part==model.bipedRightLeg||player!=null&&part==player.bipedRightLegwear){bone=SkeletonDefinition.RIGHT_LEG;sleeve=part!=model.bipedRightLeg;if(armorModel!=null)attachment=armorSlot==EntityEquipmentSlot.FEET?SkeletonDefinition.RIGHT_BOOTS:SkeletonDefinition.RIGHT_LEGGINGS;}
        else if(part==model.bipedLeftLeg||player!=null&&part==player.bipedLeftLegwear){bone=SkeletonDefinition.LEFT_LEG;sleeve=part!=model.bipedLeftLeg;if(armorModel!=null)attachment=armorSlot==EntityEquipmentSlot.FEET?SkeletonDefinition.LEFT_BOOTS:SkeletonDefinition.LEFT_LEGGINGS;}
        else return null;
        SkeletonPose rig=rig(npc);return rig==null?null:new Part(rig,bone,npc instanceof EntityNpcAlex,sleeve,part,attachment);
    }
    public static SkeletonPose rig(EntityCustomNpc npc){
        PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();if(npc==preview)return previewSkeleton;if(!state.enabled)return null;
        double partial=Minecraft.getMinecraft().getRenderPartialTicks();long tick=npc.world.getTotalWorldTime();Evaluation cached=EVALUATED.get(npc);
        if(cached==null||cached.state!=state||cached.clip!=state.clip||cached.stopped!=state.player.stopped||cached.time!=state.player.time||cached.base!=state.behaviors.base.time||cached.partial!=partial||cached.tick!=tick){cached=new Evaluation(state,partial,tick,npc instanceof EntityNpcAlex,npc.getPrimaryHand()==EnumHandSide.LEFT);EVALUATED.put(npc,cached);}return cached.rig;
    }
    public static void receive(PuppetPackets.Snapshot packet){
        Minecraft mc=Minecraft.getMinecraft();if(mc.world==null||!(mc.world.getEntityByID(packet.entity()) instanceof EntityCustomNpc))return;EntityCustomNpc npc=(EntityCustomNpc)mc.world.getEntityByID(packet.entity());
        if(packet.data()!=null&&packet.data().hasKey(PuppetNbt.ROOT))((PuppetState.Access)npc).cnpclines$puppet(PuppetNbt.readSpawn(packet.data(),npc.world.getTotalWorldTime()));
        if(mc.currentScreen instanceof PuppetWorkbench&&((PuppetWorkbench)mc.currentScreen).npc==npc)((PuppetWorkbench)mc.currentScreen).receive(packet);
    }
    private PuppetClient(){}
}
