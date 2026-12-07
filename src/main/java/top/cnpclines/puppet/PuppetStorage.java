package top.cnpclines.puppet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpcplus.api.NbtSeparationApi;

/** CNPCPlus owns external IO, verification and clone forking; Lines owns only its root. */
public final class PuppetStorage {
    private static final NbtSeparationApi STORAGE=NbtSeparationApi.register(
        ResourceLocation.fromNamespaceAndPath("cnpclines","puppet"),PuppetNbt.ROOT);
    // Verified against the 4.2.0 public registration contract; opaque fields, never decoded here.
    private static final String REFERENCE="CNPCPlusAddon:cnpclines:puppet:Id";
    private static final String MIGRATION="CNPCPlusAddon:cnpclines:puppet:State";

    public static void init() {}
    public static void save(EntityNPCInterface npc,PuppetState state,CompoundTag root) {
        if(state.unresolvedStorage!=null) {
            for(String key:state.unresolvedStorage.getAllKeys())root.put(key,state.unresolvedStorage.get(key).copy());
            return;
        }
        PuppetNbt.saveRoot(state,root);
        STORAGE.saveNpc(npc,root);
    }
    public static PuppetState load(EntityNPCInterface npc,CompoundTag root) {
        // False also means a successful inline migration; always decode the resulting tag.
        STORAGE.prepareLoad(npc,root);
        PuppetState state=PuppetNbt.loadRoot(root);
        // This registration owns exactly one root. A remaining reference without that root
        // is unresolved. Unlike makePortable, this check is also valid on a load worker.
        if(!npc.level().isClientSide&&!root.contains(PuppetNbt.ROOT)&&root.contains(REFERENCE)) {
            state.unresolvedStorage=new CompoundTag();state.storageUnavailable=true;
            for(String key:new String[]{REFERENCE,MIGRATION})
                if(root.contains(key))state.unresolvedStorage.put(key,root.get(key).copy());
            com.mojang.logging.LogUtils.getLogger().error("CNPC Lines puppet storage unavailable for {}; preserving reference",npc.getUUID());
        }
        return state;
    }
    private PuppetStorage() {}
}
