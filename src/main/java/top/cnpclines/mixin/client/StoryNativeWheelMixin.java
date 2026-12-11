package top.cnpclines.mixin.client;

import noppes.npcs.client.gui.util.GuiNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.story.client.StoryClip;

@Mixin(value=GuiNPCInterface.class,remap=false)
public class StoryNativeWheelMixin {
    @Redirect(method={"drawScreen(IIF)V","func_73863_a(IIF)V"},at=@At(value="INVOKE",target="Lorg/lwjgl/input/Mouse;getDWheel()I"),require=1)
    private int cnpclines$wheel(){return StoryClip.nativeWheel();}
}
