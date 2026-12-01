package com.mrsun.purplehand.registry;

import com.mrsun.purplehand.ViolaMod;
import com.mrsun.purplehand.entity.ViolaEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ViolaMod.MODID);

    public static final RegistryObject<EntityType<ViolaEntity>> VIOLA = ENTITIES.register("mrsun1234567",
            () -> EntityType.Builder.of(ViolaEntity::new, MobCategory.MONSTER)
                    .sized(5.0F, 4.6F).fireImmune().clientTrackingRange(16)
                    .build("mrsun1234567"));

    private ModEntities() {}
}
