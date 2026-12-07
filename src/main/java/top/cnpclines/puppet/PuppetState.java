package top.cnpclines.puppet;

/** Per-entity state; previews keep their own clock and never mutate this state. */
public final class PuppetState {
    public boolean enabled;
    public int revision;
    public PuppetAnimation.Clip clip=new PuppetAnimation.Clip("Untitled",30,java.util.Map.of(),false,true);
    public final PuppetAnimation.Player player=new PuppetAnimation.Player();
    public final PuppetBehaviors behaviors=new PuppetBehaviors();
    public final java.util.Map<PuppetAnimation.ScriptEvent,java.util.List<noppes.npcs.controllers.ScriptContainer>> scripts=new java.util.HashMap<>();
    public net.minecraft.nbt.Tag unreadable;
    public net.minecraft.nbt.CompoundTag unresolvedStorage;
    public boolean storageUnavailable;

    public interface Access {
        PuppetState cnpclines$puppet();
        void cnpclines$puppet(PuppetState state);
    }
}
