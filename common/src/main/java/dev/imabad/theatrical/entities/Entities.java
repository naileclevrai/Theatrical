package dev.imabad.theatrical.entities;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.imabad.theatrical.TheatricalRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class Entities {

    public static final DeferredRegister<EntityType<?>> ENTITIES = TheatricalRegistry.get(Registries.ENTITY_TYPE);

    public static final RegistrySupplier<EntityType<FallingFixtureEntity>> FALLING_FIXTURE = ENTITIES.register(
            "falling_fixture",
            () -> EntityType.Builder.<FallingFixtureEntity>of(FallingFixtureEntity::new, MobCategory.MISC)
                    .sized(0.75f, 0.75f)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("falling_fixture")
    );
}
