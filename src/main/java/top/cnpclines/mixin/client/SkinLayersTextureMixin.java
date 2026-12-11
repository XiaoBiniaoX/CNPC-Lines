package top.cnpclines.mixin.client;

import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.SkinLayersCompat;

@Mixin(TextureManager.class)
public abstract class SkinLayersTextureMixin {
    @Inject(method="register(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/texture/AbstractTexture;)V",at=@At("HEAD"))
    private void cnpclines$reload(ResourceLocation location,AbstractTexture texture,CallbackInfo ci) {
        SkinLayersCompat.invalidate(location);
    }
    @Inject(method="release",at=@At("HEAD"))
    private void cnpclines$release(ResourceLocation location,CallbackInfo ci) {SkinLayersCompat.invalidate(location);}
}
