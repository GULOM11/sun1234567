package com.mrsun.purplehand.registry;

import com.mrsun.purplehand.ViolaMod;
import com.mrsun.purplehand.item.TrophyItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ViolaMod.MODID);

    /** Spawn egg: binafsha teri (#8A5BA5) + qora qorachiq (#0B0B0B). */
    public static final RegistryObject<Item> VIOLA_SPAWN_EGG = ITEMS.register("mrsun1234567_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.VIOLA, 0x8A5BA5, 0x0B0B0B, new Item.Properties()));

    /** Boss kubogi - silliq OBJ modelning kichik nusxasi. */
    public static final RegistryObject<Item> VIOLA_TROPHY = ITEMS.register("mrsun1234567_trophy",
            () -> new TrophyItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    private ModItems() {}
}
