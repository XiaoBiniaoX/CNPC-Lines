package top.cnpclines.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.roles.GuiNpcPuppet;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetWorkbench;
import top.cnpclines.puppet.client.PuppetNoticeScreen;

@Mixin(value=GuiNpcPuppet.class,remap=false)
public abstract class PuppetGuiMixin {
    @Inject(method={"initGui()V","func_73866_w_()V"},at=@At("TAIL"),require=1)
    private void cnpclines$entry(CallbackInfo ci){GuiNpcPuppet gui=(GuiNpcPuppet)(Object)this;gui.addButton(new GuiNpcButton(89,gui.guiLeft+216,gui.guiTop+4,138,20,"cnpclines.puppet.title"));}
    @Inject(method={"actionPerformed(Lnet/minecraft/client/gui/GuiButton;)V","func_146284_a(Lnet/minecraft/client/gui/GuiButton;)V"},at=@At("HEAD"),cancellable=true,require=1)
    private void cnpclines$open(GuiButton button,CallbackInfo ci){if(button.id!=89)return;GuiNpcPuppet gui=(GuiNpcPuppet)(Object)this;gui.save();Minecraft.getMinecraft().displayGuiScreen(new PuppetNoticeScreen(new PuppetWorkbench(gui,(EntityCustomNpc)gui.npc)));ci.cancel();}
}
