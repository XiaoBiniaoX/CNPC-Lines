package top.cnpclines.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.mainmenu.GuiNPCGlobalMainMenu;
import noppes.npcs.client.gui.util.GuiNpcButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.story.client.StoryWorkbench;

@Mixin(value=GuiNPCGlobalMainMenu.class,remap=false)
public class GuiGlobalStoryMixin {
    @Inject(method={"initGui()V","func_73866_w_()V"},at=@At("TAIL"),require=1)
    private void cnpclines$entry(CallbackInfo ci){
        GuiNPCGlobalMainMenu self=(GuiNPCGlobalMainMenu)(Object)this;
        GuiNpcButton last=self.getButton(16);
        self.addButton(new GuiNpcButton(180,self.guiLeft+6,last==null?self.guiTop+186:last.y,74,20,"cnpclines.story.open"));
    }
    @Inject(method={"actionPerformed(Lnet/minecraft/client/gui/GuiButton;)V","func_146284_a(Lnet/minecraft/client/gui/GuiButton;)V"},at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$open(GuiButton button,CallbackInfo ci){
        if(button.id!=180)return;
        GuiNPCGlobalMainMenu self=(GuiNPCGlobalMainMenu)(Object)this;
        Minecraft.getMinecraft().displayGuiScreen(new StoryWorkbench(self,self.npc));ci.cancel();
    }
}
