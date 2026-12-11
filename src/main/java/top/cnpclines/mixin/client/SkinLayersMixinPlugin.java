package top.cnpclines.mixin.client;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** All bridge targets also exist without Skin Layers, so gate on its API instead. */
public final class SkinLayersMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() {return null;}
    @Override public boolean shouldApplyMixin(String targetClassName,String mixinClassName) {
        return getClass().getClassLoader().getResource("dev/tr7zw/skinlayers/api/SkinLayersAPI.class")!=null;
    }
    @Override public void acceptTargets(Set<String> myTargets,Set<String> otherTargets) {}
    @Override public List<String> getMixins() {return null;}
    @Override public void preApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo) {}
}
