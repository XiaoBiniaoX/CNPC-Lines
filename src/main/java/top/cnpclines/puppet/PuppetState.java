package top.cnpclines.puppet;

/** State belongs to an entity instance: never share a map across logical sides. */
public final class PuppetState {
    public boolean enabled;
    public int revision;
    public PuppetAnimation.Clip clip=PuppetAnimation.example();
    public final PuppetAnimation.Player player=new PuppetAnimation.Player();
    public final PuppetBehaviors behaviors=new PuppetBehaviors();
    /** Per-entity server execution cache; never persisted or shared with editor previews. */
    public final java.util.Map<PuppetAnimation.ScriptEvent,java.util.List<noppes.npcs.controllers.ScriptContainer>> scripts=new java.util.HashMap<>();
    /** Unknown/corrupt stored payload is kept verbatim until an explicit replacement save. */
    public net.minecraft.nbt.Tag unreadable;
    /** 只由 PuppetStorage 保留本存储的未解析引用；禁止用默认示例覆盖失败加载。 */
    public net.minecraft.nbt.CompoundTag unresolvedStorage;
    /** 网络只同步不可用状态，不把磁盘引用发给客户端。 */
    public boolean storageUnavailable;

    public interface Access {
        PuppetState cnpclines$puppet();
        void cnpclines$puppet(PuppetState state);
    }
}
