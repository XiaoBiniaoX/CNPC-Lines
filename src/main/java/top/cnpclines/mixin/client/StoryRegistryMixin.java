package top.cnpclines.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup.Provider;
import noppes.npcs.NBTTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native mail item serialization otherwise requires a local server, even on remote clients. */
@Mixin(value = NBTTags.class, remap = false)
public class StoryRegistryMixin {
    @Inject(method = "getProvider", at = @At("HEAD"), cancellable = true)
    private static void cnpclines$clientRegistry(CallbackInfoReturnable<Provider> callback) {
        if (NBTTags.server != null) return;
        var player = Minecraft.getInstance().player;
        if (player != null) callback.setReturnValue(player.registryAccess());
    }
}
