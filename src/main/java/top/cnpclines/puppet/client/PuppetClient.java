package top.cnpclines.puppet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import noppes.npcs.CustomEntities;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import top.cnpclines.puppet.PuppetAnimation;
import top.cnpclines.puppet.PuppetNbt;
import top.cnpclines.puppet.PuppetPackets;
import top.cnpclines.puppet.PuppetState;
import top.cnpclines.puppet.SkeletonDefinition;
import top.cnpclines.puppet.SkeletonPose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import java.util.Map;
import java.util.WeakHashMap;

/** Client-only preview scope. A preview pose never enters the entity's persistent state. */
public final class PuppetClient {
    public static EntityCustomNpc preview;
    public static PuppetAnimation.Pose previewPose;
    public static SkeletonPose previewSkeleton;
    public static PuppetWorkbench viewport;
    public static HumanoidModel<?> armorModel;
    public static EquipmentSlot armorSlot;
    public static net.minecraft.resources.ResourceLocation armorTexture;
    private record Evaluation(PuppetState state,PuppetAnimation.Clip clip,double time,double base,double partial,long tick,boolean stopped,SkeletonPose rig) {}
    private static final Map<EntityCustomNpc,Evaluation> EVALUATED=new WeakHashMap<>();

    public record Part(SkeletonPose rig,SkeletonDefinition bone,boolean slim,boolean sleeve,ModelPart model,SkeletonDefinition attachment) {
        public Part(SkeletonPose rig,SkeletonDefinition bone,boolean slim,boolean sleeve,ModelPart model){this(rig,bone,slim,sleeve,model,null);}
        public PuppetAnimation.Pose pose() {return rig.get(bone);}
        public SkeletonDefinition node(){return attachment==null?bone:attachment;}
    }
    /** Shared by skin and attached layers; keep CNPC's native height/scale hooks in translateAndRotate. */
    public static void transform(Part part,PoseStack stack) {
        ModelPart p=part.model();var rig=part.rig();
        var bone=part.bone()==SkeletonDefinition.HAT?SkeletonDefinition.HEAD:part.bone();
        var pose=rig.get(bone);var parent=rig.parent(bone);
        stack.mulPoseMatrix(new Matrix4f().scaling(1/16f).mul(parent).scale(16));
        stack.last().normal().mul(new Matrix3f(parent).invert().transpose());
        float[] before={p.x,p.y,p.z,p.xRot,p.yRot,p.zRot,p.xScale,p.yScale,p.zScale};
        try {
            p.x=bone.x+pose.px()+pose.ox();p.y=bone.y(part.slim())+pose.py()+pose.oy();p.z=bone.z+pose.pz()+pose.oz();
            p.xRot=SkeletonPose.rad(pose.x());p.yRot=SkeletonPose.rad(pose.y());p.zRot=SkeletonPose.rad(pose.z());
            p.xScale*=pose.sx();p.yScale*=pose.sy();p.zScale*=pose.sz();
            p.translateAndRotate(stack);
        } finally {
            p.x=before[0];p.y=before[1];p.z=before[2];p.xRot=before[3];p.yRot=before[4];p.zRot=before[5];
            p.xScale=before[6];p.yScale=before[7];p.zScale=before[8];
        }
        var attachment=part.bone()==SkeletonDefinition.HAT?SkeletonDefinition.HAT:part.attachment();
        if(attachment!=null) {
            var transform=new Matrix4f();SkeletonPose.local(transform,0,0,0,rig.get(attachment));
            stack.mulPoseMatrix(new Matrix4f().scaling(1/16f).mul(transform).scale(16));
            stack.last().normal().mul(new Matrix3f(transform).invert().transpose());
        }
    }
    public static void attach(Part part,PoseStack stack) {
        transform(part,stack);
        if(part.bone()==SkeletonDefinition.TORSO) {
            // Wings and back pieces attach to the upper torso, above the waist bend.
            var upper=part.rig().skin(SkeletonDefinition.TORSO);
            stack.mulPoseMatrix(new Matrix4f().scaling(1/16f).mul(upper).scale(16));
            stack.last().normal().mul(new Matrix3f(upper).invert().transpose());
        }
    }
    public static Part part(ModelPart part) {
        if(!(RenderNPCInterface.currentNpc instanceof EntityCustomNpc npc)||!PuppetPackets.supported(npc)) return null;
        var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(npc);
        if(!(renderer instanceof LivingEntityRenderer<?,?> living)) return null;
        var rendered=living.getModel();
        HumanoidModel<?> model;
        if(rendered instanceof PlayerModel<?> player)model=player;
        else if(living instanceof RenderCustomNpc<?,?> custom&&rendered!=custom.npcmodel)
            model=custom.otherModel instanceof HumanoidModel<?> delegated?delegated:null;
        else model=rendered instanceof HumanoidModel<?> humanoid?humanoid:null;
        if(armorModel==null&&model==null)return null;
        PlayerModel<?> player=model instanceof PlayerModel<?> value?value:null;
        SkeletonDefinition bone;
        boolean layer=false;
        SkeletonDefinition attachment=null;
        if(armorModel!=null) {
            if(part==armorModel.head||part==armorModel.hat){bone=SkeletonDefinition.HEAD;attachment=SkeletonDefinition.HELMET;}
            else if(part==armorModel.body){bone=SkeletonDefinition.TORSO;attachment=armorSlot==EquipmentSlot.LEGS?SkeletonDefinition.LEGGINGS_WAIST:SkeletonDefinition.CHESTPLATE;}
            else if(part==armorModel.rightArm){bone=SkeletonDefinition.RIGHT_ARM;attachment=SkeletonDefinition.CHESTPLATE;}
            else if(part==armorModel.leftArm){bone=SkeletonDefinition.LEFT_ARM;attachment=SkeletonDefinition.CHESTPLATE;}
            else if(part==armorModel.rightLeg){bone=SkeletonDefinition.RIGHT_LEG;attachment=armorSlot==EquipmentSlot.FEET?SkeletonDefinition.RIGHT_BOOTS:SkeletonDefinition.RIGHT_LEGGINGS;}
            else if(part==armorModel.leftLeg){bone=SkeletonDefinition.LEFT_LEG;attachment=armorSlot==EquipmentSlot.FEET?SkeletonDefinition.LEFT_BOOTS:SkeletonDefinition.LEFT_LEGGINGS;}
            else return null;
        }
        else if(part==model.rightArm)bone=SkeletonDefinition.RIGHT_ARM;
        else if(player!=null&&part==player.rightSleeve){bone=SkeletonDefinition.RIGHT_ARM;layer=true;}
        else if(part==model.leftArm)bone=SkeletonDefinition.LEFT_ARM;
        else if(player!=null&&part==player.leftSleeve){bone=SkeletonDefinition.LEFT_ARM;layer=true;}
        else if(part==model.rightLeg)bone=SkeletonDefinition.RIGHT_LEG;
        else if(player!=null&&part==player.rightPants){bone=SkeletonDefinition.RIGHT_LEG;layer=true;}
        else if(part==model.leftLeg)bone=SkeletonDefinition.LEFT_LEG;
        else if(player!=null&&part==player.leftPants){bone=SkeletonDefinition.LEFT_LEG;layer=true;}
        else if(part==model.body)bone=SkeletonDefinition.TORSO;
        else if(player!=null&&part==player.jacket){bone=SkeletonDefinition.TORSO;layer=true;}
        else if(part==model.head)bone=SkeletonDefinition.HEAD;
        else if(part==model.hat)bone=SkeletonDefinition.HAT;
        else return null;
        SkeletonPose rig=rig(npc);if(rig==null)return null;
        return new Part(rig,bone,npc.getType()==CustomEntities.entityNpcAlex,layer,part,attachment);
    }
    public static SkeletonPose rig(EntityCustomNpc npc) {
        PuppetState state=((PuppetState.Access)npc).cnpclines$puppet();
        if(npc!=preview&&!state.enabled) return null;
        boolean slim=npc.getType()==CustomEntities.entityNpcAlex;
        SkeletonPose rig;
        if(npc==preview) {
            rig=previewSkeleton;
            if(rig==null)rig=new SkeletonPose(new PuppetAnimation.Clip("preview",1,java.util.List.of(
                new PuppetAnimation.Key(0,previewPose,PuppetAnimation.Interpolation.LINEAR)),false,true),0,false,slim);
        } else {
            Evaluation cached=EVALUATED.get(npc);
            double partial=Minecraft.getInstance().getFrameTime(),time=state.player.time,base=state.behaviors.base.time;long tick=npc.level().getGameTime();
            if(cached==null||cached.state!=state||cached.clip!=state.clip||cached.time!=time||cached.base!=base||cached.partial!=partial||cached.tick!=tick||cached.stopped!=state.player.stopped) {
                cached=new Evaluation(state,state.clip,time,base,partial,tick,state.player.stopped,new SkeletonPose(boneId->state.behaviors.pose(state,boneId,partial,tick),slim,npc.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT));EVALUATED.put(npc,cached);
            }
            rig=cached.rig;
        }
        return rig;
    }

    public static void receive(PuppetPackets.Snapshot packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(packet.entity()) instanceof EntityCustomNpc npc)) return;
        // 拒绝请求没有数据；仅消费服务器提供的内联根，不操作文件或回灌原生字段。
        if(packet.data()!=null&&packet.data().contains(PuppetNbt.ROOT))
            ((PuppetState.Access)npc).cnpclines$puppet(PuppetNbt.readSpawn(packet.data(),npc.level().getGameTime()));
        if(mc.screen instanceof PuppetWorkbench screen&&screen.npc==npc) screen.receive(packet);
    }
    private PuppetClient() {}
}
