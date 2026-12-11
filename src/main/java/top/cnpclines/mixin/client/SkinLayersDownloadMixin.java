package top.cnpclines.mixin.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.shared.client.util.ImageDownloadAlt;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpclines.puppet.client.SkinLayersCompat;

/** A downloaded NPC skin replaces its fallback in the same texture object. */
@Mixin(value=ImageDownloadAlt.class,remap=false)
public abstract class SkinLayersDownloadMixin {
    @Shadow @Final public ResourceLocation location;
    @Inject(method="upload",at=@At("RETURN"))
    private void cnpclines$downloaded(NativeImage image,CallbackInfo ci) {SkinLayersCompat.invalidate(location);}
}
