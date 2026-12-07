package top.cnpclines.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import noppes.npcs.client.gui.mainmenu.GuiNPCGlobalMainMenu;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.story.client.StoryWorkbench;

@Mixin(value = GuiNPCGlobalMainMenu.class, remap = false)
public class GuiGlobalStoryMixin {
    @Inject(method = {"init()V", "m_7856_()V"}, at = @At("TAIL"), require = 1)
    private void cnpclines$entry(CallbackInfo ci) {
        GuiNPCGlobalMainMenu self = (GuiNPCGlobalMainMenu)(Object)this;
        GuiButtonNop sync=self.getButton(16);
        GuiButtonNop entry=new GuiButtonNop(self,180,self.guiLeft+6,
            sync==null?self.guiTop+186:sync.getY(),74,20,"cnpclines.story.open");
        entry.setTooltip(Tooltip.create(Component.translatable("cnpclines.story.title")));self.addButton(entry);
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true)
    private void cnpclines$open(GuiButtonNop button, CallbackInfo ci) {
        if (button.id != 180) return;
        GuiNPCGlobalMainMenu self = (GuiNPCGlobalMainMenu)(Object)this;
        Minecraft.getInstance().setScreen(new StoryWorkbench(self, self.npc));
        ci.cancel();
    }
}
