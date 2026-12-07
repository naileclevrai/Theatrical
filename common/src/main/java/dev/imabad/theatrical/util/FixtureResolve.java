package dev.imabad.theatrical.util;

import dev.imabad.theatrical.api.Fixture;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class FixtureResolve {

    private FixtureResolve() {}

    @Nullable
    public static Fixture fromId(Level level, ResourceLocation fixtureId) {
        if (level == null || fixtureId == null) {
            return null;
        }
        ResourceKey<Registry<Fixture>> key = ResourceKey.createRegistryKey(
                new ResourceLocation(fixtureId.getNamespace(), "fixtures"));
        return level.registryAccess()
                .registry(key)
                .flatMap(registry -> registry.getOptional(fixtureId))
                .orElse(null);
    }
}
