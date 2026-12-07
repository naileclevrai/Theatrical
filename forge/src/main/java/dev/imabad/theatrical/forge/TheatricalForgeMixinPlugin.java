package dev.imabad.theatrical.forge;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class TheatricalForgeMixinPlugin implements IMixinConfigPlugin {
    private static Boolean createPresent;

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains(".create.")) {
            return isCreatePresent();
        }
        return true;
    }

    private static boolean isCreatePresent() {
        if (createPresent == null) {
            try {
                Class.forName("com.simibubi.create.Create", false, Thread.currentThread().getContextClassLoader());
                createPresent = true;
            } catch (ClassNotFoundException ignored) {
                createPresent = false;
            }
        }
        return createPresent;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
