package top.cnpclines.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import top.cnpclines.story.client.StoryClip;

@Mixin(GuiGraphics.class)
public class StoryScissorMixin {
    // ModifyArgs generates synthetic Args classes that fail to load in some ModLauncher setups.
    @ModifyVariable(method="enableScissor",at=@At("HEAD"),argsOnly=true,ordinal=0,require=1)
    private int cnpclines$clipLeft(int x) {
        StoryClip.Viewport v=StoryClip.CURRENT.get();
        return v==null?x:(int)Math.floor(v.x()+x*v.scale());
    }

    @ModifyVariable(method="enableScissor",at=@At("HEAD"),argsOnly=true,ordinal=1,require=1)
    private int cnpclines$clipTop(int y) {
        StoryClip.Viewport v=StoryClip.CURRENT.get();
        return v==null?y:(int)Math.floor(v.y()+y*v.scale());
    }

    @ModifyVariable(method="enableScissor",at=@At("HEAD"),argsOnly=true,ordinal=2,require=1)
    private int cnpclines$clipRight(int x) {
        StoryClip.Viewport v=StoryClip.CURRENT.get();
        return v==null?x:(int)Math.ceil(v.x()+x*v.scale());
    }

    @ModifyVariable(method="enableScissor",at=@At("HEAD"),argsOnly=true,ordinal=3,require=1)
    private int cnpclines$clipBottom(int y) {
        StoryClip.Viewport v=StoryClip.CURRENT.get();
        return v==null?y:(int)Math.ceil(v.y()+y*v.scale());
    }
}
