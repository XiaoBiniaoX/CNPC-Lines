package top.cnpclines.puppet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpcplus.api.NbtSeparationApi;

/**
 * NBT 分离接入点：CNPCPlus 拥有文件、引用、校验和克隆分叉，Lines 只拥有 ROOT 的协议。
 * 构造器阶段注册；服务端主线程保存完整快照，客户端由 API 跳过文件操作。
 * 永久动画进入外置存储，播放时钟和编辑草稿不注册、不外置。
 */
public final class PuppetStorage {
    private static final NbtSeparationApi STORAGE=NbtSeparationApi.register(
        new ResourceLocation("cnpclines","puppet"),PuppetNbt.ROOT);
    // CNPCPlus 4.1.0 为本注册生成的两个引用字段；仅在本适配层作不透明复制，绝不解码或自行读写文件。
    // prepareLoad 的 false 无法区分迁移/失败，缺失自有根时用公开 makePortable 验证引用是否完整。
    private static final String REFERENCE="CNPCPlusAddon:cnpclines:puppet:Id";
    private static final String MIGRATION="CNPCPlusAddon:cnpclines:puppet:State";

    public static void init() {}
    public static void save(EntityNPCInterface npc,PuppetState state,CompoundTag root) {
        if(state.unresolvedStorage!=null) {
            // 文件缺失/损坏时只保留原引用，不能写默认示例，也不能让自动保存创建替代文件。
            for(String key:state.unresolvedStorage.getAllKeys())root.put(key,state.unresolvedStorage.get(key).copy());
            return;
        }
        PuppetNbt.saveRoot(state,root);
        STORAGE.saveNpc(npc,root);
    }
    public static PuppetState load(EntityNPCInterface npc,CompoundTag root) {
        // false 也可能是初次迁移，必须继续从原 compound 读取，不根据返回值跳过解码。
        STORAGE.prepareLoad(npc,root);
        PuppetState state=PuppetNbt.loadRoot(root);
        if(!npc.level().isClientSide&&!root.contains(PuppetNbt.ROOT)&&!STORAGE.makePortable(root.copy())) {
            state.unresolvedStorage=new CompoundTag();state.storageUnavailable=true;
            for(String key:new String[]{REFERENCE,MIGRATION})
                if(root.contains(key))state.unresolvedStorage.put(key,root.get(key).copy());
            com.mojang.logging.LogUtils.getLogger().error("CNPC Lines puppet storage unavailable for {}; preserving reference and disabling edits",npc.getUUID());
        }
        return state;
    }
    private PuppetStorage() {}
}
