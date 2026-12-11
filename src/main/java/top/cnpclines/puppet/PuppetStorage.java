package top.cnpclines.puppet;

import net.minecraft.nbt.NBTTagCompound;

/** Preserves the source version's opaque addon references until the target has a public addon API. */
public final class PuppetStorage {
    private static final String REFERENCE="CNPCPlusAddon:cnpclines:puppet:Id";
    private static final String MIGRATION="CNPCPlusAddon:cnpclines:puppet:State";
    public static PuppetState load(NBTTagCompound root){
        PuppetState state=PuppetNbt.loadRoot(root);
        if(root.hasKey(REFERENCE)||root.hasKey(MIGRATION)){
            NBTTagCompound preserved=new NBTTagCompound();
            for(String key:new String[]{REFERENCE,MIGRATION,PuppetNbt.ROOT})if(root.hasKey(key))preserved.setTag(key,root.getTag(key).copy());
            state.unresolvedStorage=preserved;state.storageUnavailable=true;state.enabled=false;
        }
        return state;
    }
    public static void save(PuppetState state,NBTTagCompound root){
        if(state.unresolvedStorage!=null){root.removeTag(PuppetNbt.ROOT);root.merge(state.unresolvedStorage.copy());}
        else PuppetNbt.saveRoot(state,root);
    }
    private PuppetStorage(){}
}
