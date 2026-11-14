package top.cnpclines.mixin.client;

import noppes.npcs.client.gui.util.GuiTextArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpclines.story.client.StoryClip;

@Mixin(value=GuiTextArea.class,remap=false)
public class StoryTextWheelMixin {
    @Redirect(method="updateScreen()V",at=@At(value="INVOKE",target="Lorg/lwjgl/input/Mouse;getDWheel()I"),require=1)
    private int cnpclines$wheel(){return StoryClip.nativeWheel();}
}
