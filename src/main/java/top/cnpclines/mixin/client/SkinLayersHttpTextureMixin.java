package top.cnpclines.mixin.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.HttpTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.SkinLayersCompat;

/** Player-profile skins replace a fallback without registering a new texture. */
@Mixin(HttpTexture.class)
public abstract class SkinLayersHttpTextureMixin {
    @Inject(method="upload(Lcom/mojang/blaze3d/platform/NativeImage;)V",at=@At("RETURN"))
    private void cnpclines$downloaded(NativeImage image,CallbackInfo ci) {
        SkinLayersCompat.invalidate((HttpTexture)(Object)this);
    }
}
