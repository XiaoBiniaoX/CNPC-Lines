package top.cnpclines.puppet;

/** State belongs to one entity instance; never share across logical sides. */
public final class PuppetState {
    public boolean enabled;
    public int revision;
    public PuppetAnimation.Clip clip=PuppetAnimation.example();
    public final PuppetAnimation.Player player=new PuppetAnimation.Player();
    public final PuppetBehaviors behaviors=new PuppetBehaviors();
    public final java.util.Map<PuppetAnimation.ScriptEvent,java.util.List<noppes.npcs.controllers.ScriptContainer>> scripts=new java.util.HashMap<>();
    public net.minecraft.nbt.NBTBase unreadable;
    public net.minecraft.nbt.NBTTagCompound unresolvedStorage;
    public boolean storageUnavailable;
    public interface Access {PuppetState cnpclines$puppet();void cnpclines$puppet(PuppetState state);}
}
