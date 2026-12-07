package top.cnpclines.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import noppes.npcs.client.gui.roles.GuiNpcPuppet;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.PuppetWorkbench;

@Mixin(value=GuiNpcPuppet.class,remap=false)
public class GuiPuppetMixin {
    @Inject(method={"init()V","m_7856_()V"},at=@At("TAIL"),require=1)
    private void cnpclines$entry(CallbackInfo ci) {
        GuiNpcPuppet self=(GuiNpcPuppet)(Object)this;
        self.addButton(new GuiButtonNop(self,181,self.guiLeft+238,self.guiTop+8,132,20,"cnpclines.puppet.open"));
    }
    @Inject(method="buttonEvent",at=@At("HEAD"),cancellable=true)
    private void cnpclines$open(GuiButtonNop button,CallbackInfo ci) {
        if(button.id!=181) return;
        GuiNpcPuppet self=(GuiNpcPuppet)(Object)this;
        Minecraft minecraft=Minecraft.getInstance();
        minecraft.setScreen(new AlertScreen(
            ()->minecraft.setScreen(new PuppetWorkbench(self,(EntityCustomNpc)self.npc)),
            Component.translatable("cnpclines.puppet.beta_notice_title"),
            Component.translatable("cnpclines.puppet.beta_notice"),CommonComponents.GUI_OK,true));
        ci.cancel();
    }
}
